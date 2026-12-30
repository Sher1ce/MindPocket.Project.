package cn.mindnook.mobile.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.ui.theme.MindNookTheme

/**
 * 公共章节目录快速跳转底栏（`LessonScreen` 讲义页与工作台 `对话` 页签共用）：
 * - 列出本笔记本全部章节、已学完状态与「上次学到」标记；
 * - 可选底部「直达本节讲义」主按钮（在对话页签打开时可一键跳转上课）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChapterPickerBottomSheet(
    notebookTitle: String,
    chapters: List<Triple<String, String, String>>,
    currentChapterKey: String?,
    lastStudiedChapterKey: String?,
    completedLectureKeys: Set<String>,
    onSelectChapter: (lectureKey: String) -> Unit,
    onDismiss: () -> Unit,
    onJumpToCurrentLecture: ((lectureKey: String) -> Unit)? = null,
) {
    val colors = MindNookTheme.colors
    val targetJumpKey = currentChapterKey ?: lastStudiedChapterKey ?: chapters.firstOrNull()?.first

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "切换章节",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                )
                Text(
                    text = notebookTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }

            if (chapters.isEmpty()) {
                Surface(
                    color = colors.canvas,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "本笔记本暂未生成精讲章节，上传教材或笔记后即可按章学习。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            } else {
                chapters.forEach { (lectureKey, title, subtitle) ->
                    val isCurrent = lectureKey == currentChapterKey
                    val isLastStudied = lectureKey == lastStudiedChapterKey
                    val isCompleted = lectureKey in completedLectureKeys

                    Surface(
                        color = if (isCurrent) colors.primarySoft else colors.canvas,
                        shape = RoundedCornerShape(18.dp),
                        border = if (isCurrent) null else BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                onSelectChapter(lectureKey)
                                onDismiss()
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isCurrent) colors.primary else colors.textPrimary,
                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (isLastStudied) {
                                        MineralPill(
                                            text = "上次学到",
                                            foreground = colors.amber,
                                            background = colors.amberSoft,
                                        )
                                    }
                                    if (isCompleted) {
                                        MineralPill(
                                            text = "已学完 ✓",
                                            foreground = colors.growth,
                                            background = colors.growthSoft,
                                        )
                                    }
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (isCurrent) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "当前章节",
                                    tint = colors.primary,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (onJumpToCurrentLecture != null && targetJumpKey != null) {
                Spacer(Modifier.height(2.dp))
                Button(
                    onClick = {
                        onDismiss()
                        onJumpToCurrentLecture(targetJumpKey)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.size(6.dp))
                    Text("直达本节讲义", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
