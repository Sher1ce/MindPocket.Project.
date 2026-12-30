package cn.mindnook.mobile.ui.screens.lesson

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.mock.DetailedLectureData
import cn.mindnook.mobile.ui.components.RichLearningText
import cn.mindnook.mobile.ui.components.beautifyLatex
import cn.mindnook.mobile.ui.components.pressScaleClickable
import cn.mindnook.mobile.ui.theme.EditorialBodyStyle
import cn.mindnook.mobile.ui.theme.FormulaBlockStyle
import cn.mindnook.mobile.ui.theme.MindNookTheme

/** 顶部讲解要求状态条（跨会话记忆询问 / 已定制提示 / 首次引导）。 */
@Composable
fun LessonRequirementStatusBar(
    savedRequirement: String,
    activeRequirement: String,
    confirmedForLesson: Boolean,
    onContinueReuse: () -> Unit,
    onOpenSheet: () -> Unit,
) {
    val colors = MindNookTheme.colors
    when {
        savedRequirement.isNotBlank() && !confirmedForLesson -> {
            LessonRequirementReuseBanner(
                savedRequirement = savedRequirement,
                onContinueReuse = onContinueReuse,
                onModify = onOpenSheet,
            )
        }
        activeRequirement.isNotBlank() -> {
            Surface(
                color = colors.growthSoft,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenSheet),
            ) {
                Text(
                    text = "已按你的要求定制：$activeRequirement（点此修改）",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.growth,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
        else -> {
            Surface(
                color = colors.card,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenSheet),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "这节课你想怎么听？（多举例子 / 不跳步 / 考场技巧）",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "去设置 ›",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary,
                    )
                }
            }
        }
    }
}

/** 一、本节核心目标卡片。 */
@Composable
fun LessonCoreObjectivesCard(objectives: List<String>) {
    val colors = MindNookTheme.colors
    Surface(
        color = colors.card,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("一、本节核心目标", style = MaterialTheme.typography.titleLarge, color = colors.primary)
            objectives.forEach { obj ->
                Text("•  $obj", style = EditorialBodyStyle, color = colors.textBody)
            }
        }
    }
}

/** 三、完整规则 / 公式与触发边界区块。 */
@Composable
fun LessonFormulaSection(lecture: DetailedLectureData) {
    val colors = MindNookTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("三、${lecture.formulaTitle}", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
        Surface(
            color = colors.primarySoft,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = beautifyLatex(lecture.formulaExpression),
                style = FormulaBlockStyle,
                color = colors.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
            )
        }
        Surface(
            color = colors.card,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                lecture.boundaries.forEach { b ->
                    RichLearningText(markdown = b, textColor = colors.textBody)
                }
            }
        }
    }
}

/** 五、高频踩坑清单警示卡。 */
@Composable
fun LessonPitfallsSection(pitfalls: List<String>) {
    val colors = MindNookTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("五、高频踩坑清单", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
        Surface(
            color = colors.alertSoft,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(colors.alert),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pitfalls.forEach { pitfall ->
                        RichLearningText(markdown = pitfall, textColor = colors.textBody)
                    }
                }
            }
        }
    }
}

/** 七、底部章节连贯导航栏（← 上一章 / 下一章 →）。 */
@Composable
fun LessonChapterNavBar(
    prevChapter: ChapterNavLink?,
    nextChapter: ChapterNavLink?,
    onSwitchLecture: (String) -> Unit,
) {
    val colors = MindNookTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        prevChapter?.let { prev ->
            Surface(
                color = colors.card,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .pressScaleClickable { onSwitchLecture(prev.lectureKey) },
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text("← 上一章", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    Text(
                        text = prev.shortTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        nextChapter?.let { next ->
            Surface(
                color = colors.primarySoft,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .pressScaleClickable { onSwitchLecture(next.lectureKey) },
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text("下一章 →", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                    Text(
                        text = next.shortTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
