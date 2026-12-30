package cn.mindnook.mobile.ui.screens.qa

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.memory.MemoryEntry
import cn.mindnook.mobile.data.memory.MemoryKind
import cn.mindnook.mobile.data.memory.MemoryScope
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.model.ProfileAdjustmentAction
import cn.mindnook.mobile.model.ProfileAdjustmentCreatePayload
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.SubjectSpaceSwitcher
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.components.mnStaggerEnter
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.TABULAR_NUMBERS
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive

private enum class CustomTagSection(val title: String, val hint: String) {
    GOAL("新增本学科目标", "例如：期末 90+、六级 550+、算法竞赛入门"),
    STYLE("新增通用讲解风格", "例如：多画对比表、少讲废话直给要点"),
    WEAKNESS("新增本学科薄弱点", "例如：泰勒展开阶数选择、定语从句嵌套"),
}

private data class DistilledPortraitSummary(
    val headline: String,
    val strengthText: String,
    val priorityWeaknessText: String,
    val promptDependencyText: String,
    val nextStepAction: String,
    val linkedMemoryCount: Int = 0,
)

private val VALID_BACKEND_PROFILE_SCOPES = setOf(
    MemoryScope.GLOBAL.wireValue,
    MemoryScope.SUBJECT.wireValue,
    MemoryScope.COURSE.wireValue,
    MemoryScope.KNOWLEDGE_POINT.wireValue,
)

/**
 * 学科空间联动版「我的学习画像」弹窗（3 秒速览凝练结构 + 完整编辑保存能力）：
 * - 一句核心画像（快速概括独立能力与提示依赖边界）；
 * - 3 张紧凑特征卡（当前强项 / 优先补强 / 提示依赖特征）；
 * - 下一步建议行动；
 * - 可一键展开的「微调画像与讲解偏好」编辑区，完整保留学科目标、薄弱点、风格、难度与补充说明的编辑保存能力。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LearnerPortraitSheet(
    repository: MindNookRepository,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val scope = rememberCoroutineScope()
    val savedState by LocalLearningPrefs.state.collectAsState()
    val memoryVersion by repository.localMemoryEngine.version.collectAsState()
    val runtimeConfig by AppConfig.configFlow.collectAsState()
    val activeSpace = savedState.activeSpace

    val subjectMemories = remember(activeSpace.id, memoryVersion, runtimeConfig.connectionMode) {
        repository.searchLocalMemories(
            query = "",
            subjectId = activeSpace.id,
            includeArchived = false,
            profileMode = runtimeConfig.connectionMode,
        )
    }
    val globalMemories = remember(memoryVersion, runtimeConfig.connectionMode) {
        repository.searchLocalMemories(
            query = "",
            subjectId = null,
            includeArchived = false,
            profileMode = runtimeConfig.connectionMode,
        ).filter { it.subjectId == null }
    }

    val goalPresets = listOf("期末冲刺", "考研备考", "考证通关", "日常稳步巩固")
    val stylePresets = listOf("先看例题再总结", "先讲原理再做题", "苏格拉底引导提问")

    val goals = remember(activeSpace.id, activeSpace.subjectGoals) {
        mutableStateListOf(*activeSpace.subjectGoals.toTypedArray())
    }
    val weakPoints = remember(activeSpace.id, activeSpace.subjectWeakPoints) {
        mutableStateListOf(*activeSpace.subjectWeakPoints.toTypedArray())
    }
    val styles = remember(savedState.selectedStyles) {
        mutableStateListOf(*savedState.selectedStyles.toTypedArray())
    }
    var difficulty by remember(savedState.difficultyLevel) { mutableIntStateOf(savedState.difficultyLevel) }
    var bioNote by remember(savedState.personalBioNote) { mutableStateOf(savedState.personalBioNote) }
    var defaultLessonReq by remember(savedState.defaultLessonRequirement) {
        mutableStateOf(savedState.defaultLessonRequirement)
    }
    var addingSection by remember { mutableStateOf<CustomTagSection?>(null) }
    var showEditorSection by remember { mutableStateOf(false) }

    val summary = remember(
        activeSpace.id,
        activeSpace.name,
        goals.toList(),
        weakPoints.toList(),
        styles.toList(),
        difficulty,
        subjectMemories,
        globalMemories,
    ) {
        buildDistilledPortraitSummary(
            space = activeSpace,
            goals = goals.toList(),
            weakPoints = weakPoints.toList(),
            styles = styles.toList(),
            difficulty = difficulty,
            subjectMemories = subjectMemories,
            globalMemories = globalMemories,
        )
    }

    fun saveCurrentChanges() {
        LocalLearningPrefs.updatePortrait(
            goals = goals.toList(),
            styles = styles.toList(),
            weakPoints = weakPoints.toList(),
            bioNote = bioNote.trim(),
            difficulty = difficulty,
            defaultLessonReq = defaultLessonReq.trim(),
            targetSpaceId = activeSpace.id,
        )
    }

    fun saveAndClose() {
        saveCurrentChanges()
        scope.launch {
            val resolvedScopeId = activeSpace.backendSubjectId.trim().ifBlank { activeSpace.id.trim() }
            val safeScope = if (resolvedScopeId.isNotEmpty()) {
                MemoryScope.SUBJECT.wireValue
            } else {
                MemoryScope.GLOBAL.wireValue
            }.takeIf { it in VALID_BACKEND_PROFILE_SCOPES } ?: MemoryScope.GLOBAL.wireValue
            repository.createProfileAdjustment(
                ProfileAdjustmentCreatePayload(
                    action = ProfileAdjustmentAction.PREFER,
                    scope = safeScope,
                    scopeId = if (safeScope == MemoryScope.SUBJECT.wireValue) resolvedScopeId else null,
                    field = "difficulty_level",
                    value = JsonPrimitive(difficulty),
                    reason = bioNote.ifBlank { "更新「${activeSpace.name}」专属画像与通用讲解偏好" },
                ),
            )
        }
        onDismiss()
    }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. 顶部标题栏 + 学科空间切换
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("我的学习画像", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                    Text(
                        text = "3 秒看清强弱项与下一步行动",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SubjectSpaceSwitcher(
                        compact = true,
                        onSpaceSelected = { saveCurrentChanges() },
                    )
                    TextButton(onClick = ::saveAndClose) {
                        Text("完成", color = colors.primary)
                    }
                }
            }

            // 2. 一句核心画像卡
            Surface(
                color = colors.heroTintStart,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.2.dp, colors.primary.copy(alpha = 0.28f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .mnStaggerEnter(index = 0),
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${activeSpace.subjectType} · 核心画像",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.primary,
                            )
                        }
                        MineralPill(
                            text = "难度 $difficulty/5",
                            foreground = colors.primary,
                            background = colors.primarySoft,
                        )
                    }
                    Text(
                        text = summary.headline,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (summary.linkedMemoryCount > 0) {
                        Text(
                            text = "已联动本地学习记忆 ${summary.linkedMemoryCount} 条",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = TABULAR_NUMBERS,
                            ),
                            color = colors.textSecondary,
                        )
                    }
                }
            }

            // 3. 三张紧凑特征卡（当前强项 / 优先补强 / 提示依赖特征）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CompactPortraitTraitCard(
                    label = "当前强项",
                    value = summary.strengthText,
                    icon = Icons.Rounded.Verified,
                    accentFg = colors.growth,
                    accentBg = colors.growthSoft,
                    index = 1,
                    modifier = Modifier.weight(1f),
                )
                CompactPortraitTraitCard(
                    label = "优先补强",
                    value = summary.priorityWeaknessText,
                    icon = Icons.Rounded.Flag,
                    accentFg = colors.alertInk,
                    accentBg = colors.alertSoft,
                    index = 2,
                    modifier = Modifier.weight(1f),
                )
                CompactPortraitTraitCard(
                    label = "提示依赖",
                    value = summary.promptDependencyText,
                    icon = Icons.Rounded.Lightbulb,
                    accentFg = colors.amberInk,
                    accentBg = colors.amberSoft,
                    index = 3,
                    modifier = Modifier.weight(1f),
                )
            }

            // 4. 下一步建议行动卡
            Surface(
                color = colors.canvas,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .mnStaggerEnter(index = 4),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.primarySoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = "下一步建议行动",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary,
                        )
                        Text(
                            text = summary.nextStepAction,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textBody,
                        )
                    }
                }
            }

            // 5. 折叠式「微调画像与讲解偏好」入口（完整保留原有编辑与保存能力）
            Surface(
                color = colors.subtle,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .mnPressScale(pressedScale = 0.98f) { showEditorSection = !showEditorSection },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(17.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = if (showEditorSection) "收起画像微调" else "编辑目标、薄弱点与讲解偏好",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "目标 ${goals.size} 项 · 薄弱点 ${weakPoints.size} 项 · 难度第 $difficulty 档",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = TABULAR_NUMBERS,
                                ),
                                color = colors.textSecondary,
                            )
                        }
                    }
                    Icon(
                        imageVector = if (showEditorSection) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = showEditorSection,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // 区块一：当前学科专属（目标与薄弱点）
                    Surface(
                        color = colors.canvas,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "当前学科专属",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.primary,
                                )
                                Text(
                                    text = "仅作用于「${activeSpace.name}」空间",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                )
                            }

                            EditableTagGroup(
                                title = "${activeSpace.name} · 学习目标",
                                presets = goalPresets,
                                selectedItems = goals,
                                activeBg = colors.primary,
                                activeFg = colors.onPrimary,
                                chipIdleBg = colors.card,
                                onToggle = { item -> if (item in goals) goals.remove(item) else goals.add(item) },
                                onAddCustom = { addingSection = CustomTagSection.GOAL },
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("${activeSpace.name} · 当前薄弱点", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    weakPoints.forEach { wp ->
                                        RemovableChip(
                                            text = wp,
                                            bg = colors.alertSoft,
                                            fg = colors.alert,
                                            onRemove = { weakPoints.remove(wp) },
                                        )
                                    }
                                    AddCustomChip(onClick = { addingSection = CustomTagSection.WEAKNESS })
                                }
                                if (weakPoints.isEmpty()) {
                                    Text(
                                        text = "暂未添加本学科薄弱点，点击「+ 自定义」补充",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                    )
                                }
                            }
                        }
                    }

                    HairlineDivider()

                    // 区块二：通用讲解偏好（全局共享）
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("通用讲解偏好", style = MaterialTheme.typography.titleSmall, color = colors.primary)
                            Text("所有学科空间共享，AI 问答与讲课立刻生效", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        }

                        EditableTagGroup(
                            title = "偏好讲解风格",
                            presets = stylePresets,
                            selectedItems = styles,
                            activeBg = colors.primary,
                            activeFg = colors.onPrimary,
                            chipIdleBg = colors.canvas,
                            onToggle = { item -> if (item in styles) styles.remove(item) else styles.add(item) },
                            onAddCustom = { addingSection = CustomTagSection.STYLE },
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "当前基础与出题难度（第 $difficulty 档）",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFeatureSettings = TABULAR_NUMBERS,
                                ),
                                color = colors.textPrimary,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                (1..5).forEach { lvl ->
                                    val active = difficulty == lvl
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (active) colors.primary else colors.canvas)
                                            .mnPressScale(pressedScale = 0.95f) { difficulty = lvl }
                                            .padding(vertical = 9.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "${lvl}档",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFeatureSettings = TABULAR_NUMBERS,
                                            ),
                                            color = if (active) colors.onPrimary else colors.textPrimary,
                                        )
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("默认课程讲解要求", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                if (defaultLessonReq.isNotBlank()) {
                                    Text(
                                        text = "清空",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.alert,
                                        modifier = Modifier.clickable { defaultLessonReq = "" },
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = defaultLessonReq,
                                onValueChange = { defaultLessonReq = it },
                                placeholder = { Text("例如：多举生活例子、步骤别跳步") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("我的个性化补充说明", style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                            OutlinedTextField(
                                value = bioNote,
                                onValueChange = { bioNote = it },
                                placeholder = { Text("例如：我是大一计算机专业，讲题请先给思路再给步骤") },
                                minLines = 3,
                                maxLines = 5,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            Button(
                onClick = ::saveAndClose,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("保存我的学习画像", style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    addingSection?.let { section ->
        AddCustomTagDialog(
            title = section.title,
            placeholder = section.hint,
            onConfirm = { newTag ->
                val clean = newTag.trim()
                if (clean.isNotEmpty()) {
                    when (section) {
                        CustomTagSection.GOAL -> if (clean !in goals) goals.add(clean)
                        CustomTagSection.STYLE -> if (clean !in styles) styles.add(clean)
                        CustomTagSection.WEAKNESS -> if (clean !in weakPoints) weakPoints.add(clean)
                    }
                }
                addingSection = null
            },
            onDismiss = { addingSection = null },
        )
    }
}

@Composable
private fun CompactPortraitTraitCard(
    label: String,
    value: String,
    icon: ImageVector,
    accentFg: Color,
    accentBg: Color,
    index: Int,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.card,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier.mnStaggerEnter(index = index, stepDelayMillis = 36),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accentBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentFg,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accentFg,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun buildDistilledPortraitSummary(
    space: SubjectSpace,
    goals: List<String>,
    weakPoints: List<String>,
    styles: List<String>,
    difficulty: Int,
    subjectMemories: List<MemoryEntry> = emptyList(),
    globalMemories: List<MemoryEntry> = emptyList(),
): DistilledPortraitSummary {
    val allMemories = (subjectMemories + globalMemories).distinctBy { it.id }
    val masteredMemory = subjectMemories.firstOrNull { it.kind == MemoryKind.MASTERED_FACT }
    val weakMemory = subjectMemories.firstOrNull { it.kind == MemoryKind.WEAK_POINT }
        ?: subjectMemories.firstOrNull { it.kind == MemoryKind.MISCONCEPTION }
    val preferenceMemory = subjectMemories.firstOrNull { it.kind == MemoryKind.PREFERENCE }
        ?: globalMemories.firstOrNull { it.kind == MemoryKind.PREFERENCE }
    val goalMemory = subjectMemories.firstOrNull { it.kind == MemoryKind.GOAL }
        ?: globalMemories.firstOrNull { it.kind == MemoryKind.GOAL }

    val primaryWeakness = weakMemory?.content?.let(::compactMemorySnippet) ?: weakPoints.firstOrNull()
    val primaryGoal = goalMemory?.content?.let(::compactMemorySnippet)
        ?: goals.firstOrNull()
        ?: space.goal.ifBlank { "稳步提升" }
    val prefersSocratic = styles.any { it.contains("引导") || it.contains("苏格拉底") }
    val prefersExamples = styles.any { it.contains("例题") } ||
        preferenceMemory?.content?.contains("例") == true

    val headline = when {
        weakMemory != null && masteredMemory != null ->
            "已独立巩固核心点，优先突破「${compactMemorySnippet(weakMemory.content, 18)}」"
        weakMemory != null ->
            "本地记忆已定位薄弱点：优先攻克「${compactMemorySnippet(weakMemory.content, 18)}」"
        difficulty >= 4 && primaryWeakness != null ->
            "基础独立稳固，聚焦突破「$primaryWeakness」"
        difficulty <= 2 ->
            "基础概念建立中，适合例题领航逐步独立"
        space.id == SubjectSpace.ID_MATH ->
            "基础独立稳固，变式迁移仍偏依赖提示"
        space.id == SubjectSpace.ID_ENGLISH ->
            "语法主干清晰，倒装与同义替换需减提示"
        space.id == SubjectSpace.ID_CPP ->
            "语法实现扎实，指针与容器边界易疏忽"
        else ->
            "基础独立稳固，围绕「$primaryGoal」稳步进阶"
    }

    val strengthText = masteredMemory?.content?.let { compactMemorySnippet(it, 18) } ?: when (space.id) {
        SubjectSpace.ID_MATH -> "常规极限可独立求解"
        SubjectSpace.ID_ENGLISH -> "长难句主干拆解稳"
        SubjectSpace.ID_CPP -> "基础语法与逻辑清晰"
        else -> if (difficulty >= 3) "常规题可独立完成" else "目标清晰推进稳定"
    }

    val priorityWeaknessText = primaryWeakness ?: "暂无明显短板"

    val promptDependencyText = preferenceMemory?.content?.let { compactMemorySnippet(it, 18) } ?: when {
        prefersSocratic -> "喜引导追问，低提示"
        prefersExamples && difficulty <= 3 -> "变式题偏依赖例题提示"
        difficulty >= 4 -> "提示依赖低，可冲综合"
        else -> "关键拐点仍需轻提示"
    }

    val nextStepAction = if (primaryWeakness != null) {
        "先在「知识地图」对「$primaryWeakness」完成 1 轮反向教学或无提示变式题，再推进「$primaryGoal」。"
    } else {
        "围绕「$primaryGoal」开启 1 节高阶讲义或反向教学，把熟练考点升级为「能讲明白」。"
    }

    return DistilledPortraitSummary(
        headline = headline,
        strengthText = strengthText,
        priorityWeaknessText = priorityWeaknessText,
        promptDependencyText = promptDependencyText,
        nextStepAction = nextStepAction,
        linkedMemoryCount = allMemories.size,
    )
}

private fun compactMemorySnippet(raw: String, maxChars: Int = 22): String {
    val cleaned = raw
        .removePrefix("讲解顺序偏好：")
        .removePrefix("讲解节奏偏好：")
        .removePrefix("表达风格偏好：")
        .removePrefix("学习偏好：")
        .removePrefix("学习目标：")
        .trim()
    return if (cleaned.length > maxChars) "${cleaned.take(maxChars)}…" else cleaned
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditableTagGroup(
    title: String,
    presets: List<String>,
    selectedItems: List<String>,
    activeBg: Color,
    activeFg: Color,
    chipIdleBg: Color,
    onToggle: (String) -> Unit,
    onAddCustom: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val allTags = (presets + selectedItems).distinct()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            allTags.forEach { tag ->
                val selected = tag in selectedItems
                val isCustom = tag !in presets
                if (selected && isCustom) {
                    RemovableChip(text = tag, bg = activeBg, fg = activeFg, onRemove = { onToggle(tag) })
                } else {
                    Surface(
                        color = if (selected) activeBg else chipIdleBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .mnPressScale(pressedScale = 0.96f) { onToggle(tag) },
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) activeFg else colors.textBody,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
            AddCustomChip(onClick = onAddCustom)
        }
    }
}

@Composable
private fun RemovableChip(
    text: String,
    bg: Color,
    fg: Color,
    onRemove: () -> Unit,
) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .mnPressScale(pressedScale = 0.96f, onClick = onRemove),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text, style = MaterialTheme.typography.labelMedium, color = fg)
            Icon(Icons.Rounded.Close, contentDescription = "删除", tint = fg, modifier = Modifier.size(13.dp))
        }
    }
}

@Composable
private fun AddCustomChip(onClick: () -> Unit) {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.primarySoft,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .mnPressScale(pressedScale = 0.96f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.primary, modifier = Modifier.size(14.dp))
            Text("自定义", style = MaterialTheme.typography.labelMedium, color = colors.primary)
        }
    }
}

@Composable
private fun AddCustomTagDialog(
    title: String,
    placeholder: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        title = { Text(title, color = colors.textPrimary) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(placeholder) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }) { Text("添加", color = colors.primary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = colors.textSecondary) }
        },
    )
}
