package cn.mindnook.mobile.ui.screens.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AssignmentLate
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.theme.MindNookTheme

/** 1. 顶部轻氛围个人档案头（亮色纸墨柔光过渡，暗色沉墨纯底）。 */
@Composable
fun ProfileAtmosphereHeader(
    displayName: String,
    identityTag: String,
    statsSummary: String,
    isNightTheme: Boolean,
    onAvatarClick: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val headerBgModifier = if (colors.isNight) {
        Modifier.background(colors.canvas)
    } else {
        Modifier.background(
            Brush.verticalGradient(
                colors = listOf(colors.heroTintStart, Color.Transparent),
            ),
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(headerBgModifier)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 左侧：头像 + 昵称 + 轻身份标签 + 真实统计小字（点击可登录/切换账号）
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .mnPressScale(onClick = onAvatarClick)
                    .padding(vertical = 4.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    color = colors.card,
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, colors.primary.copy(alpha = 0.24f)),
                    modifier = Modifier.size(58.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .background(colors.primarySoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Surface(
                        color = colors.primarySoft,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = identityTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = statsSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 右上角：主题 + 设置快捷图标按钮（下方 10sp 小字）
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HeaderActionIcon(
                    icon = if (isNightTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    label = "主题",
                    onClick = onToggleTheme,
                )
                HeaderActionIcon(
                    icon = Icons.Rounded.Settings,
                    label = "设置",
                    onClick = onOpenSettings,
                )
            }
        }
    }
}

@Composable
private fun HeaderActionIcon(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val colors = MindNookTheme.colors
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .mnPressScale(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colors.textPrimary,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
            color = colors.textSecondary,
        )
    }
}

/** 2. 核心聚合大卡：「我的学习」（4 列图标 + 4 列真实数据 + 底部轻提醒胶囊）。 */
@Composable
fun MyLearningAggregateCard(
    notebookCount: Int,
    sourceCount: Int,
    completedChapterCount: Int,
    pendingMistakeCount: Int,
    reminderText: String,
    onOpenPortrait: () -> Unit,
    onOpenMistakes: () -> Unit,
    onOpenFlashcards: () -> Unit,
    onOpenNotes: () -> Unit,
    onReminderClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.card,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "我的学习",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )

            // 第一层：4 列彩色柔和圆角图标入口
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LearningEntryIcon(
                    icon = Icons.Rounded.Psychology,
                    label = "学习画像",
                    tint = colors.primary,
                    bg = colors.primarySoft,
                    onClick = onOpenPortrait,
                    modifier = Modifier.weight(1f),
                )
                LearningEntryIcon(
                    icon = Icons.Rounded.AssignmentLate,
                    label = "全部错题",
                    tint = colors.alert,
                    bg = colors.alertSoft,
                    onClick = onOpenMistakes,
                    modifier = Modifier.weight(1f),
                )
                LearningEntryIcon(
                    icon = Icons.Rounded.Style,
                    label = "考前闪卡",
                    tint = colors.amber,
                    bg = colors.amberSoft,
                    onClick = onOpenFlashcards,
                    modifier = Modifier.weight(1f),
                )
                LearningEntryIcon(
                    icon = Icons.AutoMirrored.Rounded.StickyNote2,
                    label = "我的笔记",
                    tint = colors.growth,
                    bg = colors.growthSoft,
                    onClick = onOpenNotes,
                    modifier = Modifier.weight(1f),
                )
            }

            HairlineDivider()

            // 第二层：4 列真实数字概览
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LearningMetricColumn(value = notebookCount, label = "笔记本", modifier = Modifier.weight(1f))
                LearningMetricColumn(value = sourceCount, label = "资料来源", modifier = Modifier.weight(1f))
                LearningMetricColumn(value = completedChapterCount, label = "已学章节", modifier = Modifier.weight(1f))
                LearningMetricColumn(value = pendingMistakeCount, label = "待复盘", modifier = Modifier.weight(1f))
            }

            // 第三层：底部柔和浅灰胶囊提醒条
            Surface(
                color = colors.subtle,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .mnPressScale(onClick = onReminderClick),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = reminderText,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textBody,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LearningEntryIcon(
    icon: ImageVector,
    label: String,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .mnPressScale(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(bg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(23.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textBody,
            maxLines = 1,
        )
    }
}

@Composable
private fun LearningMetricColumn(
    value: Int,
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
        )
    }
}

/** 3. 视觉亮点横幅卡：「MindNook 学习报告」（松烟黛青质感横幅）。 */
@Composable
fun StudyReportBannerCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Surface(
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
            .fillMaxWidth()
            .mnPressScale(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(colors.reportBannerStart, colors.reportBannerEnd),
                    ),
                )
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.reportBannerTitle.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoGraph,
                        contentDescription = null,
                        tint = colors.reportBannerTitle,
                        modifier = Modifier.size(23.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = "MindNook 学习报告",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.reportBannerTitle,
                    )
                    Text(
                        text = "六维认知雷达 · 六档掌握度 · 防假性掌握证据",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.reportBannerSubtitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    color = colors.reportBannerCtaBg,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "立即查看",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.reportBannerCtaText,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.reportBannerCtaText,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 4. 「更多服务」4 列清爽工具网格（2 行 × 4 列共 8 个真实可用工具）。 */
@Composable
fun MoreServicesGridCard(
    onPhotoQa: () -> Unit,
    onImportMaterial: () -> Unit,
    onLessonPreference: () -> Unit,
    onCommunityDiscover: () -> Unit,
    onLearningGoals: () -> Unit,
    onClearCache: () -> Unit,
    onFeedback: () -> Unit,
    onAboutUs: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.card,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "更多服务",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                ServiceGridItem(Icons.Rounded.CameraAlt, "拍照答疑", onPhotoQa, Modifier.weight(1f))
                ServiceGridItem(Icons.Rounded.UploadFile, "导入资料", onImportMaterial, Modifier.weight(1f))
                ServiceGridItem(Icons.Rounded.Tune, "讲解偏好", onLessonPreference, Modifier.weight(1f))
                ServiceGridItem(Icons.Rounded.Bookmarks, "社区收藏", onCommunityDiscover, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                ServiceGridItem(Icons.Rounded.Flag, "学习目标", onLearningGoals, Modifier.weight(1f))
                ServiceGridItem(Icons.Rounded.CleaningServices, "清理缓存", onClearCache, Modifier.weight(1f))
                ServiceGridItem(Icons.Rounded.Feedback, "意见反馈", onFeedback, Modifier.weight(1f))
                ServiceGridItem(Icons.Rounded.Info, "关于我们", onAboutUs, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ServiceGridItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .mnPressScale(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colors.textBody,
            modifier = Modifier.size(23.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
            maxLines = 1,
        )
    }
}
