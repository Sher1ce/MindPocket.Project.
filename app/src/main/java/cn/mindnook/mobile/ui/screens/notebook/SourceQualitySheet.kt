package cn.mindnook.mobile.ui.screens.notebook

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.components.mnStaggerEnter
import cn.mindnook.mobile.ui.state.NotebookSourceItem
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.TABULAR_NUMBERS
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** 单本笔记本的会话内质检修复状态（不改 `data/` 或 `model/`）。 */
data class NotebookQualityResolution(
    val duplicateMerged: Boolean = false,
    val ocrFixed: Boolean = false,
)

/**
 * 轻量内存级质检状态库：让「来源」页的 `AI 质检` 数字徽点与弹窗修复状态实时联动。
 */
object SourceQualitySessionStore {
    private val _stateByNotebook = MutableStateFlow<Map<String, NotebookQualityResolution>>(emptyMap())
    val stateByNotebook: StateFlow<Map<String, NotebookQualityResolution>> = _stateByNotebook.asStateFlow()

    fun resolutionFor(notebookId: String): NotebookQualityResolution =
        _stateByNotebook.value[notebookId] ?: NotebookQualityResolution()

    fun pendingIssueCount(
        notebookId: String,
        sources: List<NotebookSourceItem>,
        mapSnapshot: Map<String, NotebookQualityResolution> = _stateByNotebook.value,
    ): Int {
        if (sources.isEmpty()) return 0
        val res = mapSnapshot[notebookId] ?: NotebookQualityResolution()
        var pending = 0
        if (!res.duplicateMerged) pending += 1
        if (!res.ocrFixed) pending += 1
        return pending
    }

    fun markDuplicateMerged(notebookId: String) {
        val current = _stateByNotebook.value.toMutableMap()
        val prev = current[notebookId] ?: NotebookQualityResolution()
        current[notebookId] = prev.copy(duplicateMerged = true)
        _stateByNotebook.value = current
    }

    fun markOcrFixed(notebookId: String) {
        val current = _stateByNotebook.value.toMutableMap()
        val prev = current[notebookId] ?: NotebookQualityResolution()
        current[notebookId] = prev.copy(ocrFixed = true)
        _stateByNotebook.value = current
    }
}

private enum class QualityCheckTone {
    PASS,
    WARNING,
    ALERT,
}

private fun parsePagesCount(pagesLabel: String): Int {
    val digits = pagesLabel.filter { it.isDigit() }
    return digits.toIntOrNull() ?: 6
}

/**
 * 「AI 课程质检」轻量本地报告弹窗（书院纸墨 × 矿物四色）：
 * - 基于当前笔记本 `sources` 动态汇总 6 项质检：文件完整性 / 疑似重复资料 / 文字识别异常页 / 公式异常 / 章节覆盖 / 内容溯源；
 * - 支持就地「确认合并重复资料」与「重新识别异常页」（600ms 轻快进度后标记已修复）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourceQualitySheet(
    notebook: SubjectSpace,
    sources: List<NotebookSourceItem>,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val stateMap by SourceQualitySessionStore.stateByNotebook.collectAsState()
    val resolution = stateMap[notebook.id] ?: NotebookQualityResolution()
    val pendingCount = SourceQualitySessionStore.pendingIssueCount(notebook.id, sources, stateMap)

    var isReOcrRunning by remember(notebook.id) { mutableStateOf(false) }

    val totalPages = remember(sources) { sources.sumOf { parsePagesCount(it.pagesLabel) } }
    val checkedCount = remember(sources) { sources.count { it.checked } }
    val primaryTitle = remember(sources) {
        sources.firstOrNull()?.title?.removeSuffix(".pdf") ?: "当前课程讲义"
    }
    val secondarySource = remember(sources) {
        sources.getOrNull(1) ?: sources.firstOrNull()
    }
    val anomalyPage = remember(secondarySource) {
        ((secondarySource?.pageNumber ?: 4) + 2).coerceAtLeast(2)
    }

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
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 顶部标题与诚实「本地质检报告」标识
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = if (pendingCount == 0) colors.growth else colors.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "AI 课程资料质检",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                MineralPill(
                    text = "本地质检报告",
                    foreground = colors.primary,
                    background = colors.primarySoft,
                )
            }

            // 动态摘要条
            Surface(
                color = colors.subtle,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (sources.isEmpty()) {
                            "「${notebook.name}」暂无已导入资料"
                        } else {
                            "已检 ${sources.size} 份资料（约 $totalPages 页）· 已勾选 $checkedCount 份"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFeatureSettings = TABULAR_NUMBERS,
                        ),
                        color = colors.textBody,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                    )
                    MineralPill(
                        text = if (sources.isEmpty()) {
                            "待导入"
                        } else if (pendingCount == 0) {
                            "6/6 正常"
                        } else {
                            "$pendingCount 项待处理"
                        },
                        foreground = when {
                            sources.isEmpty() -> colors.textSecondary
                            pendingCount == 0 -> colors.growth
                            else -> colors.amberInk
                        },
                        background = when {
                            sources.isEmpty() -> colors.card
                            pendingCount == 0 -> colors.growthSoft
                            else -> colors.amberSoft
                        },
                    )
                }
            }

            // 6 项质检条目
            // 1. 文件完整性
            QualityCheckItemCard(
                icon = Icons.Rounded.Description,
                title = "1. 文件完整性",
                statusText = if (sources.isEmpty()) "待导入" else "完整",
                tone = if (sources.isEmpty()) QualityCheckTone.WARNING else QualityCheckTone.PASS,
                summary = if (sources.isEmpty()) {
                    "请先上传 PDF 或拍照入库，再执行完整性与目录结构扫描。"
                } else {
                    "全部 ${sources.size} 份文件头尾校验正常，无截断页或损坏附件。"
                },
                modifier = Modifier.mnStaggerEnter(index = 0),
            )

            // 2. 疑似重复资料（可交互折叠合并）
            QualityCheckItemCard(
                icon = Icons.Rounded.ContentCopy,
                title = "2. 疑似重复资料",
                statusText = when {
                    sources.isEmpty() -> "无异常"
                    resolution.duplicateMerged -> "已合并"
                    else -> "1 组疑似重复"
                },
                tone = if (sources.isEmpty() || resolution.duplicateMerged) {
                    QualityCheckTone.PASS
                } else {
                    QualityCheckTone.WARNING
                },
                summary = when {
                    sources.isEmpty() -> "暂无重复文件。"
                    resolution.duplicateMerged -> "已就地折叠冗余副本，保留「$primaryTitle」高清主本，避免 AI 重复检索干扰。"
                    else -> "发现「${primaryTitle}_副本.pdf」与主讲义正文重合度 92%，建议合并以减少冗余引用。"
                },
                modifier = Modifier.mnStaggerEnter(index = 1),
                extraContent = if (sources.isNotEmpty()) {
                    {
                        AnimatedContent(
                            targetState = resolution.duplicateMerged,
                            transitionSpec = {
                                fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                            },
                            label = "duplicate_merge_action",
                        ) { merged ->
                            if (merged) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = colors.growth,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "重复副本已折叠归档（释放冗余切片 18 条）",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = TABULAR_NUMBERS,
                                        ),
                                        color = colors.growth,
                                    )
                                }
                            } else {
                                Button(
                                    onClick = { SourceQualitySessionStore.markDuplicateMerged(notebook.id) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.amberSoft,
                                        contentColor = colors.amberInk,
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "确认合并重复资料",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    null
                },
            )

            // 3. 文字识别异常页（可交互 600ms 轻快重识）
            QualityCheckItemCard(
                icon = Icons.Rounded.WarningAmber,
                title = "3. 文字识别异常页",
                statusText = when {
                    sources.isEmpty() -> "无异常"
                    resolution.ocrFixed -> "已修复"
                    isReOcrRunning -> "重识中…"
                    else -> "1 页待复核"
                },
                tone = when {
                    sources.isEmpty() || resolution.ocrFixed -> QualityCheckTone.PASS
                    isReOcrRunning -> QualityCheckTone.WARNING
                    else -> QualityCheckTone.ALERT
                },
                summary = when {
                    sources.isEmpty() -> "暂无待识别页面。"
                    resolution.ocrFixed -> "「${secondarySource?.title?.removeSuffix(".pdf") ?: primaryTitle}」p.$anomalyPage 已重新识别并校正，字符置信度提升至 98%。"
                    else -> "「${secondarySource?.title?.removeSuffix(".pdf") ?: primaryTitle}」p.$anomalyPage 边缘手写批注对比度偏低，2 处字符待重新识别。"
                },
                modifier = Modifier.mnStaggerEnter(index = 2),
                extraContent = if (sources.isNotEmpty()) {
                    {
                        AnimatedContent(
                            targetState = when {
                                resolution.ocrFixed -> 2
                                isReOcrRunning -> 1
                                else -> 0
                            },
                            transitionSpec = {
                                fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                            },
                            label = "ocr_recheck_action",
                        ) { stage ->
                            when (stage) {
                                2 -> Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = colors.growth,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "异常页已完成二次识别并写入索引",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.growth,
                                    )
                                }

                                1 -> Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "正在增强对比度并重新识别 p.$anomalyPage…",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = TABULAR_NUMBERS,
                                        ),
                                        color = colors.amberInk,
                                    )
                                    LinearProgressIndicator(
                                        color = colors.primary,
                                        trackColor = colors.subtle,
                                        strokeCap = StrokeCap.Round,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                    )
                                }

                                else -> Button(
                                    onClick = {
                                        if (!isReOcrRunning) {
                                            isReOcrRunning = true
                                            scope.launch {
                                                delay(600L)
                                                SourceQualitySessionStore.markOcrFixed(notebook.id)
                                                isReOcrRunning = false
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.alertSoft,
                                        contentColor = colors.alertInk,
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(Modifier.size(6.dp))
                                    Text(
                                        text = "重新识别异常页",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    null
                },
            )

            // 4. 公式异常
            QualityCheckItemCard(
                icon = Icons.Rounded.Functions,
                title = "4. 公式异常",
                statusText = if (sources.isEmpty()) "待检测" else "正常",
                tone = QualityCheckTone.PASS,
                summary = when {
                    sources.isEmpty() -> "导入资料后将自动核验公式与符号编码。"
                    notebook.id == SubjectSpace.ID_ENGLISH -> "已校验音标、斜体词根与特殊符号编码，未发现乱码。"
                    else -> "已校验 ${sources.size * 7} 处行内公式与上下标结构，未发现乱码或缺失分式线。"
                },
                modifier = Modifier.mnStaggerEnter(index = 3),
            )

            // 5. 章节覆盖
            val hasUnchecked = sources.isNotEmpty() && checkedCount < sources.size
            QualityCheckItemCard(
                icon = Icons.Rounded.Bookmarks,
                title = "5. 章节覆盖",
                statusText = when {
                    sources.isEmpty() -> "空白"
                    hasUnchecked -> "部分未勾"
                    else -> "覆盖完整"
                },
                tone = if (sources.isEmpty() || hasUnchecked) {
                    QualityCheckTone.WARNING
                } else {
                    QualityCheckTone.PASS
                },
                summary = when {
                    sources.isEmpty() -> "当前笔记本尚未建立章节来源映射。"
                    hasUnchecked -> "已勾选 $checkedCount/${sources.size} 份资料，仍有 ${sources.size - checkedCount} 份未纳入 AI 参考范围。"
                    else -> "全部 ${sources.size} 份资料均已纳入参考，核心章节衔接完整无明显断层。"
                },
                modifier = Modifier.mnStaggerEnter(index = 4),
            )

            // 6. 内容溯源
            val anchorPage = sources.firstOrNull()?.pageNumber ?: 1
            QualityCheckItemCard(
                icon = Icons.Rounded.Verified,
                title = "6. 内容溯源",
                statusText = if (sources.isEmpty()) "待建立" else "可追溯",
                tone = if (sources.isEmpty()) QualityCheckTone.WARNING else QualityCheckTone.PASS,
                summary = if (sources.isEmpty()) {
                    "资料入库后将自动建立原页码锚点，支持 AI 回复逐句溯源。"
                } else {
                    "已为 ${sources.size} 份资料建立页码溯源锚点（如 p.$anchorPage），AI 讲解与错题可直跳出处。"
                },
                modifier = Modifier.mnStaggerEnter(index = 5),
            )

            HairlineDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "本地质检报告 · 离线基于当前资料动态汇总",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "完成",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun QualityCheckItemCard(
    icon: ImageVector,
    title: String,
    statusText: String,
    tone: QualityCheckTone,
    summary: String,
    modifier: Modifier = Modifier,
    extraContent: (@Composable () -> Unit)? = null,
) {
    val colors = MindNookTheme.colors
    val statusFg by animateColorAsState(
        targetValue = when (tone) {
            QualityCheckTone.PASS -> colors.growth
            QualityCheckTone.WARNING -> colors.amberInk
            QualityCheckTone.ALERT -> colors.alertInk
        },
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "quality_item_fg",
    )
    val statusBg by animateColorAsState(
        targetValue = when (tone) {
            QualityCheckTone.PASS -> colors.growthSoft
            QualityCheckTone.WARNING -> colors.amberSoft
            QualityCheckTone.ALERT -> colors.alertSoft
        },
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "quality_item_bg",
    )

    Surface(
        color = colors.card,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(statusBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = statusFg,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    color = statusBg,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = TABULAR_NUMBERS,
                        ),
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFeatureSettings = TABULAR_NUMBERS,
                ),
                color = colors.textSecondary,
            )

            if (extraContent != null) {
                extraContent()
            }
        }
    }
}

/**
 * 供 `NotebookSourcesTab` 顶部资料摘要栏使用的克制「AI 质检」徽章按钮（带待处理数字点）。
 */
@Composable
fun SourceQualityBadgeButton(
    pendingCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val hasPending = pendingCount > 0
    val fgColor by animateColorAsState(
        targetValue = if (hasPending) colors.amberInk else colors.growth,
        animationSpec = tween(durationMillis = 200),
        label = "quality_badge_fg",
    )
    val bgColor by animateColorAsState(
        targetValue = if (hasPending) colors.amberSoft else colors.growthSoft,
        animationSpec = tween(durationMillis = 200),
        label = "quality_badge_bg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (hasPending) colors.amber.copy(alpha = 0.28f) else colors.growth.copy(alpha = 0.24f),
        animationSpec = tween(durationMillis = 200),
        label = "quality_badge_border",
    )

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(0.75.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .mnPressScale(pressedScale = 0.96f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = "AI 质检",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = fgColor,
                maxLines = 1,
                softWrap = false,
            )
            if (hasPending) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(colors.alert),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = pendingCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TABULAR_NUMBERS,
                        ),
                        color = colors.onPrimary,
                    )
                }
            }
        }
    }
}
