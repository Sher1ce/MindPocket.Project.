package cn.mindnook.mobile.ui.screens.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.memory.MemoryEntry
import cn.mindnook.mobile.data.memory.MemoryKind
import cn.mindnook.mobile.data.memory.MemorySource
import cn.mindnook.mobile.data.memory.MemoryUndoToken
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.components.rememberMindNookHaptics
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.TABULAR_NUMBERS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** 面向用户的 3 个简洁记忆分类（绝不暴露底层工程字段）。 */
private enum class MemoryFilterCategory(
    val label: String,
    val kinds: Set<MemoryKind>,
) {
    PREFERENCE(
        label = "我的偏好",
        kinds = setOf(MemoryKind.PREFERENCE, MemoryKind.GOAL),
    ),
    WEAKNESS(
        label = "易错与薄弱",
        kinds = setOf(MemoryKind.MISCONCEPTION, MemoryKind.WEAK_POINT),
    ),
    MASTERED(
        label = "已攻克",
        kinds = setOf(MemoryKind.MASTERED_FACT),
    ),
}

/**
 * 「记得的事」AI 记忆管理底栏：
 * - 直连本地记忆引擎（[MindNookRepository.searchLocalMemories]、[MindNookRepository.toggleLocalMemoryPin]、
 *   [MindNookRepository.deleteLocalMemory]、[MindNookRepository.restoreLocalMemory] 与 `localMemoryEngine.version`）；
 * - 全程使用自然人话，提供「我的偏好 / 易错与薄弱 / 已攻克」3 个筛选胶囊、搜索、置顶与删除后一键撤销。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryManagerSheet(
    repository: MindNookRepository,
    notebookNames: Map<String, String>,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val haptics = rememberMindNookHaptics()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val runtimeConfig by AppConfig.configFlow.collectAsState()
    val memoryVersion by repository.localMemoryEngine.version.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<MemoryFilterCategory?>(null) }
    var pendingUndoToken by remember { mutableStateOf<MemoryUndoToken?>(null) }
    var undoBannerText by remember { mutableStateOf<String?>(null) }

    // 撤销提示条 5 秒自动收起
    LaunchedEffect(pendingUndoToken?.tokenId) {
        if (pendingUndoToken != null) {
            delay(5000L)
            pendingUndoToken = null
            undoBannerText = null
        }
    }

    // 实时读取当前模式下的本地记忆列表（在 IO 线程查询 SQLite，随 version 递增自动刷新）
    val allEntries by produceState<List<MemoryEntry>>(
        initialValue = emptyList(),
        key1 = memoryVersion,
        key2 = runtimeConfig.connectionMode,
        key3 = searchQuery,
    ) {
        value = withContext(Dispatchers.IO) {
            repository.searchLocalMemories(
                query = searchQuery,
                profileMode = runtimeConfig.connectionMode,
            )
        }
    }

    val categoryCounts = remember(allEntries) {
        MemoryFilterCategory.entries.associateWith { cat ->
            allEntries.count { it.kind in cat.kinds }
        }
    }

    val displayedEntries = remember(allEntries, selectedCategory) {
        val filter = selectedCategory
        if (filter == null) allEntries else allEntries.filter { it.kind in filter.kinds }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.canvas,
        contentColor = colors.textPrimary,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 标题区
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = "记得的事",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "我在平时对话和复测中为你记下的习惯与薄弱点",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                    Surface(
                        color = colors.primarySoft,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = "共 ${allEntries.size} 条",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = TABULAR_NUMBERS,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = colors.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }

                // 搜索框
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "搜索记住的习惯、易错点或知识点…",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "搜索",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(19.dp),
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "清空搜索",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.border,
                        focusedContainerColor = colors.card,
                        unfocusedContainerColor = colors.card,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                )

                // 3 个简洁筛选胶囊：我的偏好 / 易错与薄弱 / 已攻克（再次点击取消筛选查看全部）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MemoryFilterCategory.entries.forEach { category ->
                        val selected = selectedCategory == category
                        val count = categoryCounts[category] ?: 0
                        val (activeFg, activeBg) = when (category) {
                            MemoryFilterCategory.PREFERENCE -> colors.primary to colors.primarySoft
                            MemoryFilterCategory.WEAKNESS -> colors.amberInk to colors.amberSoft
                            MemoryFilterCategory.MASTERED -> colors.growth to colors.growthSoft
                        }
                        Surface(
                            color = if (selected) activeBg else colors.card,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) activeFg.copy(alpha = 0.55f) else colors.border,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(999.dp))
                                .mnPressScale(pressedScale = 0.96f) {
                                    selectedCategory = if (selected) null else category
                                },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = category.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) activeFg else colors.textPrimary,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (count > 0) {
                                    Spacer(Modifier.size(4.dp))
                                    Text(
                                        text = count.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = TABULAR_NUMBERS,
                                        ),
                                        color = if (selected) activeFg else colors.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                }

                // 记忆列表或空状态
                if (displayedEntries.isEmpty()) {
                    MemoryEmptyStateCard(
                        hasSearchOrFilter = searchQuery.isNotBlank() || selectedCategory != null,
                        onClearFilter = {
                            searchQuery = ""
                            selectedCategory = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 2.dp,
                            bottom = if (pendingUndoToken != null) 88.dp else 28.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(displayedEntries, key = { it.id }) { entry ->
                            MemoryEntryCard(
                                entry = entry,
                                subjectName = entry.subjectId?.let { notebookNames[it] },
                                onTogglePin = {
                                    haptics.selection()
                                    repository.toggleLocalMemoryPin(
                                        id = entry.id,
                                        profileMode = runtimeConfig.connectionMode,
                                    )
                                },
                                onDelete = {
                                    haptics.warning()
                                    val token = repository.deleteLocalMemory(
                                        id = entry.id,
                                        profileMode = runtimeConfig.connectionMode,
                                    )
                                    if (token != null) {
                                        pendingUndoToken = token
                                        undoBannerText = "已删除"
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // 删除后一键撤销浮条（「已删除 [撤销]」）
            androidx.compose.animation.AnimatedVisibility(
                visible = pendingUndoToken != null && undoBannerText != null,
                enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                Surface(
                    color = colors.textPrimary,
                    shape = RoundedCornerShape(14.dp),
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = undoBannerText ?: "已删除",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.card,
                        )
                        TextButton(
                            onClick = {
                                val token = pendingUndoToken
                                if (token != null) {
                                    haptics.confirm()
                                    repository.restoreLocalMemory(token)
                                }
                                pendingUndoToken = null
                                undoBannerText = null
                            },
                        ) {
                            Text(
                                text = "撤销",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.amberSoft,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryEntryCard(
    entry: MemoryEntry,
    subjectName: String?,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val (kindLabel, kindFg, kindBg) = when (entry.kind) {
        MemoryKind.PREFERENCE -> Triple("学习偏好", colors.primary, colors.primarySoft)
        MemoryKind.GOAL -> Triple("学习目标", colors.primary, colors.primarySoft)
        MemoryKind.MISCONCEPTION -> Triple("易错误区", colors.alertInk, colors.alertSoft)
        MemoryKind.WEAK_POINT -> Triple("薄弱点", colors.amberInk, colors.amberSoft)
        MemoryKind.MASTERED_FACT -> Triple("已攻克", colors.growth, colors.growthSoft)
    }

    Surface(
        color = colors.card,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (entry.pinned) 1.2.dp else 1.dp,
            color = if (entry.pinned) colors.primary.copy(alpha = 0.42f) else colors.border,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 顶部标签与操作按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    MineralPill(
                        text = kindLabel,
                        foreground = kindFg,
                        background = kindBg,
                    )
                    if (!subjectName.isNullOrBlank()) {
                        Surface(
                            color = colors.subtle,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                text = subjectName,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    if (entry.pinned) {
                        Text(
                            text = "已置顶",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = if (entry.pinned) "取消置顶" else "置顶",
                            tint = if (entry.pinned) colors.primary else colors.textSecondary,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "删除",
                            tint = colors.alertInk,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            // 正文内容
            Text(
                text = entry.content,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
            )

            // 底部柔和元信息（纯人话来源 + 相对时间）
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "来自${friendlyMemorySource(entry.source)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                )
                Text(
                    text = formatRelativeMemoryTime(entry.updatedAt),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = TABULAR_NUMBERS,
                    ),
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun MemoryEmptyStateCard(
    hasSearchOrFilter: Boolean,
    onClearFilter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.card,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primarySoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bookmark,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = if (hasSearchOrFilter) {
                    "没有找到匹配的记录"
                } else {
                    "还没有记下什么"
                },
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
            )
            Text(
                text = if (hasSearchOrFilter) {
                    "换个关键词，或者取消分类筛选查看全部记住的内容。"
                } else {
                    "平时多聊两句或做次复测，我就会慢慢记住。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
            if (hasSearchOrFilter) {
                TextButton(onClick = onClearFilter) {
                    Text("查看全部", color = colors.primary)
                }
            }
        }
    }
}

private fun friendlyMemorySource(source: MemorySource): String = when (source) {
    MemorySource.REVERSE_TEACHING -> "反向教学"
    MemorySource.DAILY_RETEST -> "每日复测"
    MemorySource.SELF_QUIZ -> "随堂自测"
    MemorySource.CHAT -> "平时对话"
    MemorySource.USER_MANUAL -> "手动记下"
    MemorySource.LLM_EXTRACTED -> "对话整理"
}

private fun formatRelativeMemoryTime(timestampMs: Long): String {
    val diffMs = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    val hours = diffMs / 3_600_000L
    val days = diffMs / 86_400_000L
    return when {
        minutes < 1L -> "刚刚"
        minutes < 60L -> "${minutes} 分钟前"
        hours < 24L -> "${hours} 小时前"
        days == 1L -> "昨天"
        days < 30L -> "${days} 天前"
        else -> "较早以前"
    }
}
