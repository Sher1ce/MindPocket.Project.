package cn.mindnook.mobile.ui.screens.notebook

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.mock.ArchivedWeakQuestion
import cn.mindnook.mobile.data.mock.ExamCarelessReminder
import cn.mindnook.mobile.ui.state.CustomWeakMistakeItem
import cn.mindnook.mobile.ui.theme.MindNookTheme

/**
 * 工作台「学习」页签 · 子视图 3「错题本」：
 * - 整合自测收录错题、`薄弱收录（不会）` 与 `考前提醒（粗心）`；
 * - 每条卡片均配备「重学 / 巩固」按钮，点击自动带上下文进入「对话」页发出一轮精讲或变式题。
 */
@Composable
fun NotebookMistakesSubView(
    customMistakes: List<CustomWeakMistakeItem>,
    weakQuestions: List<ArchivedWeakQuestion>,
    carelessReminders: List<ExamCarelessReminder>,
    onRelearnInChat: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val allWeak = remember(customMistakes, weakQuestions) {
        customMistakes.map {
            ArchivedWeakQuestion(
                id = it.id,
                title = it.title,
                summary = it.summary,
                dateLabel = it.dateLabel,
                relearnPrompt = it.relearnPrompt,
            )
        } + weakQuestions
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (allWeak.isEmpty() && carelessReminders.isEmpty()) {
            item {
                Surface(
                    color = colors.card,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("本笔记本暂无错题记录", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(
                            text = "拍题答疑或在「笔记」工坊做随堂自测答错后，可一键收入到这里随时重学。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
        } else {
            if (allWeak.isNotEmpty()) {
                item {
                    Text("薄弱收录（不会）", style = MaterialTheme.typography.titleSmall, color = colors.textSecondary)
                }
                items(allWeak, key = { it.id }) { item ->
                    Surface(
                        color = colors.card,
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.BookmarkBorder, contentDescription = null, tint = colors.primary, modifier = Modifier.size(15.dp))
                                Text(item.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            }
                            Text(item.summary, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(item.dateLabel, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                Surface(
                                    color = colors.primarySoft,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onRelearnInChat(item.relearnPrompt) },
                                ) {
                                    Text(
                                        text = "重学 / 巩固 ▸",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.primary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (carelessReminders.isNotEmpty()) {
                item {
                    Text("考前提醒（粗心）", style = MaterialTheme.typography.titleSmall, color = colors.textSecondary)
                }
                items(carelessReminders, key = { it.id }) { reminder ->
                    Surface(
                        color = colors.amberSoft,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = colors.amber, modifier = Modifier.size(16.dp))
                                Text("避坑提醒", style = MaterialTheme.typography.labelLarge, color = colors.amber)
                            }
                            Text(reminder.tip, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary, fontWeight = FontWeight.Medium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(reminder.originNote, style = MaterialTheme.typography.bodySmall, color = colors.amber, modifier = Modifier.weight(1f))
                                Surface(
                                    color = colors.card,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            val prompt = "我之前在这个易错点上粗心丢分了：「${reminder.tip}」（${reminder.originNote}）。请帮我复盘这个避坑要点，并出 1 道专门考察该易错点的不剧透变式题。"
                                            onRelearnInChat(prompt)
                                        },
                                ) {
                                    Text(
                                        text = "变式巩固 ▸",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.amber,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
