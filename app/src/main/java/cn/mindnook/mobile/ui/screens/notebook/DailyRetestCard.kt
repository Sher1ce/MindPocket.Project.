package cn.mindnook.mobile.ui.screens.notebook

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.memory.MemoryEntry
import cn.mindnook.mobile.data.memory.MemoryKind
import cn.mindnook.mobile.data.memory.MemorySource
import cn.mindnook.mobile.data.memory.MemoryTokenizer
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.isReducedMotionEnabled
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.components.rememberMindNookHaptics
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookRadius
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.TABULAR_NUMBERS
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_DAILY_RETEST_ITEMS = 3

private enum class RetestItemStatus {
    FAILED_RETEST,
    HINT_DEPENDENT,
    PASSED,
}

private data class DailyRetestItem(
    val id: String,
    val topicKey: String,
    val subjectId: String,
    val title: String,
    val status: RetestItemStatus,
    val statusLabel: String,
    val reverseTopicId: String,
    val promptDetail: String = "",
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Int = 0,
    val wrongHint: String = "",
    val passNote: String,
    val relatedMemoryIds: List<String> = emptyList(),
    val latestUpdatedAt: Long = 0L,
    val isSample: Boolean = false,
)

private data class DailyRetestSnapshot(
    val items: List<DailyRetestItem>,
    val isSampleFallback: Boolean,
    val totalLocalMemoryCount: Int,
)

private fun defaultDailyRetestItems(): List<DailyRetestItem> = listOf(
    DailyRetestItem(
        id = "retest_integration_parts",
        topicKey = "retest_integration_parts",
        subjectId = SubjectSpace.ID_MATH,
        title = "分部积分法",
        status = RetestItemStatus.FAILED_RETEST,
        statusLabel = "复测未通过",
        reverseTopicId = "limit_vs_value",
        question = "计算 ∫ x·e^x dx 时，按 ∫ u dv = uv − ∫ v du 应优先选哪项作 u？",
        options = listOf(
            "u = x，dv = e^x dx（求导后降次）",
            "u = e^x，dv = x dx（多项式先积分）",
            "两者计算量相同，任选均可",
        ),
        correctIndex = 0,
        wrongHint = "口诀「反对幂指三」：多项式 x 排在指数函数 e^x 前，设 u = x 求导一次即可消去 x。",
        passNote = "已无提示独立通过 · 下次延迟复测安排在 4 天后",
        isSample = true,
    ),
    DailyRetestItem(
        id = "retest_lhopital",
        topicKey = "retest_lhopital",
        subjectId = SubjectSpace.ID_MATH,
        title = "洛必达法则",
        status = RetestItemStatus.HINT_DEPENDENT,
        statusLabel = "依赖提示待独立验证",
        reverseTopicId = "lhopital_conditions",
        question = "求 lim(x→∞) (x + sin x)/x 时，求导后出现 1 + cos x 震荡，说明什么？",
        options = listOf(
            "原极限一定不存在",
            "仅说明洛必达失效，应拆项 1 + (sin x)/x 得 1",
            "需要继续求二阶导再判断",
        ),
        correctIndex = 1,
        wrongHint = "洛必达是充分非必要条件：导数比震荡只说明该法失效，退回拆项即可直接得 1。",
        passNote = "已独立辨析失效陷阱 · 移出遗忘预警队列",
        isSample = true,
    ),
    DailyRetestItem(
        id = "retest_continuity",
        topicKey = "retest_continuity",
        subjectId = SubjectSpace.ID_MATH,
        title = "函数连续性",
        status = RetestItemStatus.PASSED,
        statusLabel = "已通过复测",
        reverseTopicId = "limit_vs_value",
        question = "函数 f(x) 在 x₀ 处连续的充要条件是什么？",
        options = listOf(
            "只需在 x₀ 处有定义",
            "左右极限均存在即可",
            "极限存在且等于该点函数值 f(x₀)",
        ),
        correctIndex = 2,
        wrongHint = "连续需要同时满足：有定义、极限存在、且极限值恰好等于 f(x₀)。",
        passNote = "已无提示独立通过 · 下次复测安排在 6 天后",
        isSample = true,
    ),
)

private val KNOWN_REVERSE_TOPIC_IDS = setOf(
    "limit_vs_value",
    "lhopital_conditions",
    "binary_search_bounds",
)

private fun buildRetestSnapshotFromMemories(
    entries: List<MemoryEntry>,
    nowMs: Long = System.currentTimeMillis(),
): DailyRetestSnapshot {
    // 仅当当前模式本地记忆库为空时，才回退展示精选入门示例项
    if (entries.isEmpty()) {
        return DailyRetestSnapshot(
            items = defaultDailyRetestItems(),
            isSampleFallback = true,
            totalLocalMemoryCount = 0,
        )
    }

    val pendingMemories = entries.filter {
        it.kind == MemoryKind.WEAK_POINT || it.kind == MemoryKind.MISCONCEPTION
    }

    // 同一学科 + 同一主题键去重聚合，避免弱点与误区重复占行
    val groupedPending = LinkedHashMap<String, MutableList<MemoryEntry>>()
    pendingMemories.forEach { entry ->
        val topicKey = deriveMemoryTopicKey(entry)
        val groupKey = "${entry.subjectId.orEmpty()}::$topicKey"
        groupedPending.getOrPut(groupKey) { mutableListOf() }.add(entry)
    }

    val activePendingItems = groupedPending.entries
        .take(MAX_DAILY_RETEST_ITEMS)
        .map { (groupKey, groupEntries) ->
            val primary = groupEntries.maxByOrNull { it.updatedAt } ?: groupEntries.first()
            val topicKey = deriveMemoryTopicKey(primary)
            val subjectId = primary.subjectId?.takeIf { it.isNotBlank() } ?: SubjectSpace.ID_MATH
            val title = extractMemoryTitle(primary)
            val isHintDependent = primary.kind == MemoryKind.WEAK_POINT &&
                (primary.content.contains("依赖提示") || primary.content.contains("借助提示"))
            val status = if (isHintDependent) {
                RetestItemStatus.HINT_DEPENDENT
            } else {
                RetestItemStatus.FAILED_RETEST
            }
            val statusLabel = when {
                isHintDependent -> "依赖提示待独立验证"
                primary.kind == MemoryKind.MISCONCEPTION -> "易错误区待巩固"
                else -> "薄弱点待复测"
            }
            DailyRetestItem(
                id = "mem_$groupKey",
                topicKey = topicKey,
                subjectId = subjectId,
                title = title,
                status = status,
                statusLabel = statusLabel,
                reverseTopicId = resolveReverseTopicId(primary),
                promptDetail = primary.content,
                passNote = "已无提示独立通过 · 已写入本地掌握记录",
                relatedMemoryIds = groupEntries.map { it.id },
                latestUpdatedAt = groupEntries.maxOf { it.updatedAt },
                isSample = false,
            )
        }

    val pendingKeys = activePendingItems.map { "${it.subjectId}::${it.topicKey}" }.toSet()
    val todayPassedItems = if (activePendingItems.size < MAX_DAILY_RETEST_ITEMS) {
        entries
            .filter {
                it.kind == MemoryKind.MASTERED_FACT &&
                    it.source == MemorySource.DAILY_RETEST &&
                    isSameLocalDay(it.updatedAt, nowMs)
            }
            .mapNotNull { entry ->
                val topicKey = deriveMemoryTopicKey(entry)
                val subjectId = entry.subjectId?.takeIf { it.isNotBlank() } ?: SubjectSpace.ID_MATH
                val dedupeKey = "$subjectId::$topicKey"
                if (dedupeKey in pendingKeys) return@mapNotNull null
                dedupeKey to DailyRetestItem(
                    id = "passed_${entry.id}",
                    topicKey = topicKey,
                    subjectId = subjectId,
                    title = extractMemoryTitle(entry),
                    status = RetestItemStatus.PASSED,
                    statusLabel = "已通过复测",
                    reverseTopicId = resolveReverseTopicId(entry),
                    promptDetail = entry.content,
                    passNote = entry.content.ifBlank { "已无提示独立通过 · 移出遗忘预警队列" },
                    relatedMemoryIds = listOf(entry.id),
                    latestUpdatedAt = entry.updatedAt,
                    isSample = false,
                )
            }
            .distinctBy { it.first }
            .take(MAX_DAILY_RETEST_ITEMS - activePendingItems.size)
            .map { it.second }
    } else {
        emptyList()
    }

    return DailyRetestSnapshot(
        items = activePendingItems + todayPassedItems,
        isSampleFallback = false,
        totalLocalMemoryCount = entries.size,
    )
}

private fun deriveMemoryTopicKey(entry: MemoryEntry): String {
    val scopeId = entry.scopeId?.trim()?.takeIf { it.isNotEmpty() }
    if (scopeId != null) {
        return MemoryTokenizer.normalizeSlug(scopeId, fallback = entry.id)
    }
    val slotKey = entry.slotKey?.trim()?.takeIf { it.isNotEmpty() }
    if (slotKey != null) {
        val stripped = slotKey
            .removePrefix("weak_point:")
            .removePrefix("mastered:")
            .removePrefix("misconception:")
        if (stripped.isNotBlank()) {
            return MemoryTokenizer.normalizeSlug(stripped, fallback = entry.id)
        }
    }
    return MemoryTokenizer.normalizeSlug(entry.id, fallback = "topic")
}

private fun extractMemoryTitle(entry: MemoryEntry): String {
    val content = entry.content.trim()
    val quoteStart = content.indexOf('「')
    val quoteEnd = if (quoteStart >= 0) content.indexOf('」', quoteStart + 1) else -1
    if (quoteStart >= 0 && quoteEnd > quoteStart + 1) {
        val quoted = content.substring(quoteStart + 1, quoteEnd).trim()
        if (quoted.isNotEmpty()) return quoted
    }

    val colonIdx = content.indexOfFirst { it == '：' || it == ':' }
    if (colonIdx in 2..18) {
        val prefix = content.substring(0, colonIdx)
            .removePrefix("易错误区")
            .removePrefix("薄弱点")
            .trim()
        if (prefix.length >= 2) return prefix
    }

    return if (content.length <= 16) {
        content
    } else {
        content.take(15).trimEnd('，', '。', '、', '；', '：') + "…"
    }
}

private fun resolveReverseTopicId(entry: MemoryEntry): String {
    val scopeId = entry.scopeId?.trim()
    if (scopeId != null && scopeId in KNOWN_REVERSE_TOPIC_IDS) {
        return scopeId
    }
    val text = "${entry.slotKey.orEmpty()} ${entry.content}"
    return when {
        text.contains("洛必达") || text.contains("lhopital", ignoreCase = true) -> "lhopital_conditions"
        text.contains("二分") || text.contains("binary_search", ignoreCase = true) -> "binary_search_bounds"
        text.contains("极限") || text.contains("连续") -> "limit_vs_value"
        else -> defaultReverseTeachingTopicForNotebook(entry.subjectId ?: SubjectSpace.ID_MATH)
    }
}

private fun isSameLocalDay(timestampMs: Long, nowMs: Long): Boolean {
    val a = Calendar.getInstance().apply { timeInMillis = timestampMs }
    val b = Calendar.getInstance().apply { timeInMillis = nowMs }
    return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}

/**
 * 书架顶部「今日 10 分钟复测 · 遗忘预警」轻卡片（书院纸墨 × 矿物四色）：
 * - 响应式监听当前 `profileMode` 下的本地记忆库（严格隔离 `MOCK` / `DIRECT_LLM` / `BACKEND`）；
 * - 优先展示真实的 `WEAK_POINT` / `MISCONCEPTION` 记忆（最多 3 条），仅当当前模式本地记忆库为空时回退展示入门示例并轻标「示例」；
 * - 真实记录的无提示确认「独立答对 / 参考了提示」直写 `LocalMemoryEngine.recordDailyRetestOutcome(...)`。
 */
@Composable
fun DailyRetestCard(
    onOpenReverseTeaching: (topicId: String) -> Unit,
    repository: MindNookRepository? = null,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reducedMotion = isReducedMotionEnabled()
    val haptics = rememberMindNookHaptics()
    val runtimeConfig by AppConfig.configFlow.collectAsState()
    val currentMode = runtimeConfig.connectionMode
    val memoryEngine = remember(repository, context) {
        FallbackLocalMemoryEngineHolder.resolve(repository, context)
    }
    val memoryVersion by memoryEngine.version.collectAsState()

    // 按当前 profileMode 隔离状态，切换模式瞬间清空旧模式镜像，杜绝跨模式串台
    var snapshot by remember(currentMode) {
        mutableStateOf(
            DailyRetestSnapshot(
                items = emptyList(),
                isSampleFallback = false,
                totalLocalMemoryCount = 0,
            ),
        )
    }
    var hasLoadedMode by remember(currentMode) { mutableStateOf(false) }
    var sampleStatusOverrides by remember(currentMode) {
        mutableStateOf<Map<String, RetestItemStatus>>(emptyMap())
    }
    var expandedItemId by remember(currentMode) { mutableStateOf<String?>(null) }

    LaunchedEffect(repository, memoryEngine, currentMode, memoryVersion) {
        val persisted = withContext(Dispatchers.IO) {
            runCatching {
                repository?.searchLocalMemories(
                    query = "",
                    profileMode = currentMode,
                ) ?: memoryEngine.search(
                    profileMode = currentMode,
                    query = "",
                )
            }.getOrDefault(emptyList())
        }
        snapshot = buildRetestSnapshotFromMemories(persisted)
        hasLoadedMode = true
    }

    val items = remember(snapshot, sampleStatusOverrides) {
        if (!snapshot.isSampleFallback || sampleStatusOverrides.isEmpty()) {
            snapshot.items
        } else {
            snapshot.items.map { item ->
                val overrideStatus = sampleStatusOverrides[item.id] ?: return@map item
                item.copy(
                    status = overrideStatus,
                    statusLabel = when (overrideStatus) {
                        RetestItemStatus.PASSED -> "已通过复测"
                        RetestItemStatus.HINT_DEPENDENT -> "依赖提示待独立验证"
                        RetestItemStatus.FAILED_RETEST -> "复测未通过"
                    },
                )
            }
        }
    }

    val isSample = snapshot.isSampleFallback
    val isQuietAllClear = hasLoadedMode && !isSample && items.isEmpty()
    val totalCount = items.size
    val passedCount = items.count { it.status == RetestItemStatus.PASSED }
    val pendingCount = (totalCount - passedCount).coerceAtLeast(0)
    val progressFraction = when {
        isQuietAllClear -> 1f
        totalCount == 0 -> 0f
        else -> passedCount.toFloat() / totalCount.toFloat()
    }
    val allPassed = isQuietAllClear || (totalCount > 0 && pendingCount == 0)

    val ringColor by animateColorAsState(
        targetValue = if (allPassed) colors.growth else colors.primary,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        label = "retest_ring_color",
    )

    Surface(
        color = colors.card,
        shape = MindNookRadius.CardShape,
        border = BorderStroke(
            width = 1.dp,
            color = if (allPassed) colors.growth.copy(alpha = 0.28f) else colors.border,
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 顶部摘要栏：微型 Canvas 进度环 + 标题 + 遗忘预警/已巩固徽章（空库回退时角标极轻标注「示例」）
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MiniRetestProgressRing(
                    progress = progressFraction,
                    centerLabel = if (isQuietAllClear) "稳" else "$passedCount/$totalCount",
                    ringColor = ringColor,
                    trackColor = colors.subtle,
                    textColor = if (isQuietAllClear) colors.growth else colors.textPrimary,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = when {
                            !hasLoadedMode -> "正在读取今日复测…"
                            isQuietAllClear -> "今日暂无待复测薄弱点"
                            allPassed -> "今日 10 分钟复测已全部巩固"
                            else -> "今日只需 10 分钟 · $pendingCount 项待巩固"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = TABULAR_NUMBERS,
                        ),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = when {
                            !hasLoadedMode -> "按当前模式读取本地学习记忆"
                            isQuietAllClear -> "已记住 ${snapshot.totalLocalMemoryCount} 条学习记录 · 暂无遗忘预警"
                            isSample -> "暂无本地记录 · 先用入门示例体验无提示复测"
                            allPassed -> "全部 $totalCount 项已无提示独立验证 · 遗忘曲线已稳固"
                            else -> "来自你的本地薄弱点与误区 · 点任一项无提示自检"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = TABULAR_NUMBERS,
                        ),
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isSample) {
                    Surface(
                        color = colors.subtle,
                        shape = MindNookRadius.ChipShape,
                        border = BorderStroke(1.dp, colors.border),
                    ) {
                        Text(
                            text = if (allPassed) "已巩固 · 示例" else "示例",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = if (allPassed) colors.growth else colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                } else if (hasLoadedMode) {
                    MineralPill(
                        text = when {
                            isQuietAllClear -> "状态良好"
                            allPassed -> "已巩固"
                            else -> "遗忘预警"
                        },
                        foreground = if (allPassed) colors.growth else colors.alertInk,
                        background = if (allPassed) colors.growthSoft else colors.alertSoft,
                    )
                }
            }

            if (isQuietAllClear) {
                HairlineDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "想主动检验掌握度？用「讲给我听」讲一遍核心概念",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(MindNookRadius.ChipShape)
                            .mnPressScale(pressedScale = 0.95f) {
                                haptics.selection()
                                onOpenReverseTeaching("limit_vs_value")
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "讲给我听",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = colors.primary,
                        )
                    }
                }
            } else if (items.isNotEmpty()) {
                HairlineDivider()

                // 最多 3 条精炼状态行（支持行内轻量展开无提示自检）
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items.forEachIndexed { idx, item ->
                        val expanded = expandedItemId == item.id
                        RetestStatusRow(
                            item = item,
                            expanded = expanded,
                            reducedMotion = reducedMotion,
                            onToggleExpand = {
                                expandedItemId = if (expanded) null else item.id
                            },
                            onConfirmIndependentPass = {
                                haptics.confirm()
                                expandedItemId = null
                                if (item.isSample) {
                                    // 入门示例仅本地体验，不向真实模式记忆仓写入伪造高数记录
                                    sampleStatusOverrides = sampleStatusOverrides + (item.id to RetestItemStatus.PASSED)
                                } else {
                                    val mode = currentMode
                                    scope.launch(Dispatchers.IO) {
                                        runCatching {
                                            val results = memoryEngine.recordDailyRetestOutcome(
                                                profileMode = mode,
                                                subjectId = item.subjectId,
                                                topicKey = item.topicKey,
                                                topicTitle = item.title,
                                                passed = true,
                                                usedHint = false,
                                                dedupeKey = "retest_pass_${item.topicKey}_${item.latestUpdatedAt}",
                                            )
                                            if (results.isNotEmpty()) {
                                                item.relatedMemoryIds.forEach { memId ->
                                                    memoryEngine.archive(
                                                        id = memId,
                                                        archived = true,
                                                        profileMode = mode,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            onMarkUsedHint = {
                                haptics.warning()
                                if (item.isSample) {
                                    sampleStatusOverrides = sampleStatusOverrides + (item.id to RetestItemStatus.HINT_DEPENDENT)
                                } else {
                                    val mode = currentMode
                                    scope.launch(Dispatchers.IO) {
                                        runCatching {
                                            memoryEngine.recordDailyRetestOutcome(
                                                profileMode = mode,
                                                subjectId = item.subjectId,
                                                topicKey = item.topicKey,
                                                topicTitle = item.title,
                                                passed = true,
                                                usedHint = true,
                                                errorNote = "快检参考了提示",
                                                dedupeKey = "retest_hint_${item.topicKey}_${item.latestUpdatedAt}",
                                            )
                                        }
                                    }
                                }
                            },
                            onOpenReverseTeaching = {
                                onOpenReverseTeaching(item.reverseTopicId)
                            },
                        )
                        if (idx < items.lastIndex) {
                            HairlineDivider(modifier = Modifier.padding(vertical = 2.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniRetestProgressRing(
    progress: Float,
    centerLabel: String,
    ringColor: Color,
    trackColor: Color,
    textColor: Color,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "retest_ring_sweep",
    )

    Box(
        modifier = Modifier.size(40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(40.dp)) {
            val strokeWidth = 4.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
            if (animatedProgress > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }
        Text(
            text = centerLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = TABULAR_NUMBERS,
            ),
            color = textColor,
        )
    }
}

@Composable
private fun RetestStatusRow(
    item: DailyRetestItem,
    expanded: Boolean,
    reducedMotion: Boolean,
    onToggleExpand: () -> Unit,
    onConfirmIndependentPass: () -> Unit,
    onMarkUsedHint: () -> Unit,
    onOpenReverseTeaching: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val isPassed = item.status == RetestItemStatus.PASSED
    val statusFg by animateColorAsState(
        targetValue = when (item.status) {
            RetestItemStatus.FAILED_RETEST -> colors.alertInk
            RetestItemStatus.HINT_DEPENDENT -> colors.amberInk
            RetestItemStatus.PASSED -> colors.growth
        },
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "retest_row_fg",
    )
    val dotColor by animateColorAsState(
        targetValue = when (item.status) {
            RetestItemStatus.FAILED_RETEST -> colors.alert
            RetestItemStatus.HINT_DEPENDENT -> colors.amber
            RetestItemStatus.PASSED -> colors.growth
        },
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "retest_row_dot",
    )

    var selectedOption by remember(item.id, item.status) { mutableIntStateOf(-1) }
    var markedHintNotice by remember(item.id) { mutableStateOf(false) }

    LaunchedEffect(isPassed) {
        if (isPassed) {
            markedHintNotice = false
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(MindNookRadius.ControlShape)
                .mnPressScale(pressedScale = 0.985f, onClick = onToggleExpand)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isPassed) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = colors.growth,
                    modifier = Modifier.size(15.dp),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                ),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "· ${item.statusLabel}",
                style = MaterialTheme.typography.bodySmall,
                color = statusFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(17.dp),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = if (reducedMotion) {
                fadeIn(tween(100))
            } else {
                fadeIn(tween(180)) + expandVertically(tween(220, easing = FastOutSlowInEasing))
            },
            exit = if (reducedMotion) {
                fadeOut(tween(100))
            } else {
                fadeOut(tween(150)) + shrinkVertically(tween(180, easing = FastOutSlowInEasing))
            },
        ) {
            Surface(
                color = colors.subtle,
                shape = MindNookRadius.ControlShape,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 6.dp),
            ) {
                if (isPassed) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.passNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.growth,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                        )
                        Text(
                            text = "讲给我听",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primary,
                            modifier = Modifier
                                .clip(MindNookRadius.ChipShape)
                                .mnPressScale(pressedScale = 0.95f, onClick = onOpenReverseTeaching)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        // 顶部标头：无提示自检 + 一键反向教学
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (item.options.isNotEmpty()) {
                                    "无提示快检 · 独立答对才点亮巩固"
                                } else {
                                    "无提示自检 · 独立讲清才点亮巩固"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textSecondary,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier
                                    .clip(MindNookRadius.ChipShape)
                                    .mnPressScale(pressedScale = 0.95f, onClick = onOpenReverseTeaching)
                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = colors.amberInk,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "讲给我听",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.amberInk,
                                )
                            }
                        }

                        if (item.options.isNotEmpty()) {
                            // 入门示例交互快检
                            Text(
                                text = item.question,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = colors.textPrimary,
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                item.options.forEachIndexed { optIdx, optionText ->
                                    val isSelected = selectedOption == optIdx
                                    val isCorrectPick = isSelected && optIdx == item.correctIndex
                                    val isWrongPick = isSelected && optIdx != item.correctIndex
                                    val optionBorder = when {
                                        isCorrectPick -> colors.growth.copy(alpha = 0.65f)
                                        isWrongPick -> colors.alert.copy(alpha = 0.65f)
                                        else -> colors.border
                                    }
                                    val optionBg = when {
                                        isCorrectPick -> colors.growthSoft
                                        isWrongPick -> colors.alertSoft
                                        else -> colors.card
                                    }
                                    Surface(
                                        color = optionBg,
                                        shape = MindNookRadius.ControlShape,
                                        border = BorderStroke(1.dp, optionBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MindNookRadius.ControlShape)
                                            .mnPressScale(pressedScale = 0.985f) {
                                                selectedOption = optIdx
                                                markedHintNotice = false
                                            },
                                    ) {
                                        Text(
                                            text = "${('A' + optIdx)}. $optionText",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = when {
                                                isCorrectPick -> colors.growth
                                                isWrongPick -> colors.alertInk
                                                else -> colors.textBody
                                            },
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                            }

                            if (selectedOption != -1 && selectedOption != item.correctIndex) {
                                Text(
                                    text = item.wrongHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.alertInk,
                                )
                            } else if (selectedOption == item.correctIndex) {
                                RetestHonestConfirmRow(
                                    markedHintNotice = markedHintNotice,
                                    onConfirmIndependentPass = onConfirmIndependentPass,
                                    onMarkUsedHint = {
                                        markedHintNotice = true
                                        onMarkUsedHint()
                                    },
                                )
                            }
                        } else {
                            // 真实本地记忆薄弱点 / 易错误区无提示自检
                            Surface(
                                color = colors.card,
                                shape = MindNookRadius.ControlShape,
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = item.promptDetail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                )
                            }
                            Text(
                                text = "先不看资料在心里复述核心结论与反例，再诚实确认：",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                            )
                            RetestHonestConfirmRow(
                                markedHintNotice = markedHintNotice,
                                onConfirmIndependentPass = onConfirmIndependentPass,
                                onMarkUsedHint = {
                                    markedHintNotice = true
                                    onMarkUsedHint()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RetestHonestConfirmRow(
    markedHintNotice: Boolean,
    onConfirmIndependentPass: () -> Unit,
    onMarkUsedHint: () -> Unit,
) {
    val colors = MindNookTheme.colors
    if (markedHintNotice) {
        Text(
            text = "已诚实记录为「依赖提示」，不虚标已掌握；下次无提示答对即可点亮竹石青。",
            style = MaterialTheme.typography.bodySmall,
            color = colors.amberInk,
        )
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onConfirmIndependentPass,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.growth,
                    contentColor = colors.onPrimary,
                ),
                shape = MindNookRadius.ControlShape,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.size(5.dp))
                Text(
                    text = "独立答对 · 确认巩固",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Surface(
                color = colors.amberSoft,
                shape = MindNookRadius.ControlShape,
                border = BorderStroke(1.dp, colors.amber.copy(alpha = 0.3f)),
                modifier = Modifier
                    .clip(MindNookRadius.ControlShape)
                    .mnPressScale(pressedScale = 0.96f, hapticEnabled = false) {
                        onMarkUsedHint()
                    },
            ) {
                Text(
                    text = "参考了提示",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    color = colors.amberInk,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }
    }
}
