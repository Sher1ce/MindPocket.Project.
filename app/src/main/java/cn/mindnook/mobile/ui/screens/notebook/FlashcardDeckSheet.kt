package cn.mindnook.mobile.ui.screens.notebook

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.ui.components.CompletionCheckBadge
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.rememberMindNookHaptics
import cn.mindnook.mobile.ui.state.LocalLearningPrefs
import cn.mindnook.mobile.ui.state.NotebookFlashcardItem
import cn.mindnook.mobile.ui.theme.MindNookTheme

/**
 * 交互式「考点闪卡」翻转背诵大底栏（ColorOS 极简质感，完整适配深浅色主题）：
 * - 正面：高频考点提问 / 易错陷阱 + 来源标注；
 * - 点击卡片 3D 翻转背面：核心结论、秒杀口诀与简明解析；
 * - 底部双按钮：`还没熟（稍后再看）` / `已掌握 ✓`，实时持久化更新掌握进度。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlashcardDeckSheet(
    notebookTitle: String,
    cards: List<NotebookFlashcardItem>,
    onDismiss: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val haptics = rememberMindNookHaptics()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var onlyUnmastered by remember { mutableStateOf(false) }
    var roundQueueIds by remember { mutableStateOf(cards.map { it.id }) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }
    var finishedRound by remember { mutableStateOf(cards.isEmpty()) }

    val cardsById = remember(cards) { cards.associateBy { it.id } }
    val deck = remember(roundQueueIds, cardsById) {
        roundQueueIds.mapNotNull { cardsById[it] }
    }

    val masteredCount = cards.count { it.mastered }
    val safeIndex = currentIndex.coerceIn(0, (deck.size - 1).coerceAtLeast(0))
    val currentCard = if (finishedRound) null else deck.getOrNull(safeIndex)

    fun startRound(unmasteredOnly: Boolean) {
        onlyUnmastered = unmasteredOnly
        val nextIds = if (unmasteredOnly) {
            cards.filter { !it.mastered }.map { it.id }
        } else {
            cards.map { it.id }
        }
        roundQueueIds = nextIds
        currentIndex = 0
        isFlipped = false
        finishedRound = nextIds.isEmpty()
    }

    fun advanceCard(markMastered: Boolean) {
        val card = currentCard ?: return
        if (markMastered) {
            haptics.confirm()
        }
        LocalLearningPrefs.setFlashcardMastered(card.id, markMastered)
        isFlipped = false
        if (onlyUnmastered && markMastered) {
            // 仅刷未掌握模式下标「已掌握」时正确收缩本轮队列，不回跳第 0 张
            val nextQueue = roundQueueIds.filterNot { it == card.id }
            roundQueueIds = nextQueue
            if (nextQueue.isEmpty() || safeIndex >= nextQueue.size) {
                finishedRound = true
                currentIndex = 0
            } else {
                currentIndex = safeIndex
            }
        } else {
            if (safeIndex + 1 < deck.size) {
                currentIndex = safeIndex + 1
            } else {
                finishedRound = true
            }
        }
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
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 顶栏：标题 + 已掌握计数 + 关闭
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("考点闪卡", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                    Text(
                        text = "$notebookTitle · 已掌握 $masteredCount/${cards.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text("关闭", color = colors.textSecondary)
                }
            }

            // 极细 4dp 掌握进度条
            val progress = if (cards.isEmpty()) 0f else (masteredCount.toFloat() / cards.size.toFloat())
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.subtle),
            ) {
                if (progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.growth),
                    )
                }
            }

            if (finishedRound || currentCard == null) {
                FlashcardRoundSummary(
                    totalCount = cards.size,
                    masteredCount = masteredCount,
                    onReviewUnmastered = { startRound(unmasteredOnly = true) },
                    onRestartAll = { startRound(unmasteredOnly = false) },
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "第 ${safeIndex + 1} / ${deck.size} 张",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                    )
                    MineralPill(
                        text = if (currentCard.mastered) "已掌握 ✓" else "待巩固",
                        foreground = if (currentCard.mastered) colors.growth else colors.amber,
                        background = if (currentCard.mastered) colors.growthSoft else colors.amberSoft,
                    )
                }

                // 3D 翻转闪卡主面
                val rotation by animateFloatAsState(
                    targetValue = if (isFlipped) 180f else 0f,
                    animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = Spring.DampingRatioNoBouncy),
                    label = "flashcard_flip",
                )
                val showingBack = rotation > 90f

                Surface(
                    color = if (showingBack) colors.primarySoft else colors.canvas,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, if (showingBack) colors.primary.copy(alpha = 0.25f) else colors.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp)
                        .graphicsLayer {
                            rotationY = rotation
                            cameraDistance = 12f * density
                        }
                        .clip(RoundedCornerShape(24.dp))
                        .clickable { isFlipped = !isFlipped },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                if (showingBack) rotationY = 180f
                            }
                            .verticalScroll(rememberScrollState())
                            .padding(22.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            MineralPill(
                                text = if (showingBack) "核心结论与口诀" else "考点提问 · 点击翻转",
                                foreground = if (showingBack) colors.growth else colors.primary,
                                background = if (showingBack) colors.growthSoft else colors.primarySoft,
                            )
                            Text(
                                text = if (showingBack) currentCard.backAnswer else currentCard.frontPrompt,
                                style = if (showingBack) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                fontWeight = if (showingBack) FontWeight.Normal else FontWeight.Medium,
                            )
                        }
                        Spacer(Modifier.height(20.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = currentCard.sourceLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Rounded.Flip,
                                contentDescription = "翻转卡片",
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // 底部等高双按钮：还没熟 / 已掌握 ✓
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        onClick = { advanceCard(markMastered = false) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.amberSoft,
                            contentColor = colors.amber,
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Text(
                            text = "还没熟（稍后再看）",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                    Button(
                        onClick = { advanceCard(markMastered = true) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.growth,
                            contentColor = colors.onPrimary,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(
                            text = "已掌握",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlashcardRoundSummary(
    totalCount: Int,
    masteredCount: Int,
    onReviewUnmastered: () -> Unit,
    onRestartAll: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val remaining = (totalCount - masteredCount).coerceAtLeast(0)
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CompletionCheckBadge(
                title = if (remaining == 0) "本组考点闪卡已全部掌握！" else "本轮复习完成",
                subtitle = if (remaining == 0) {
                    "全部 $totalCount 张核心考点都已记牢，继续保持！"
                } else {
                    "已掌握 $masteredCount / $totalCount 张，还剩 $remaining 张待巩固。"
                },
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (remaining > 0) {
                    Button(
                        onClick = onReviewUnmastered,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("再刷未掌握 ($remaining)", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Button(
                    onClick = onRestartAll,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primarySoft,
                        contentColor = colors.primary,
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("全部重刷", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
