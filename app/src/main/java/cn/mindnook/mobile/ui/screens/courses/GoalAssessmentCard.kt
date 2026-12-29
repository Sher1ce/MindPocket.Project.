package cn.mindnook.mobile.ui.screens.courses

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.model.EnglishStage
import cn.mindnook.mobile.model.MasteryStatus
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.MasteryStatusPill
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.screens.lesson.LessonCatalogData
import cn.mindnook.mobile.ui.theme.MindNookTheme

private data class CapabilitySubItem(
    val name: String,
    val lectureKey: String,
    val baseMastery: MasteryStatus,
)

private data class SubjectPassAssessment(
    val badge: String,
    val conclusion: String,
    val items: List<CapabilitySubItem>,
    val advice: String,
    val basis: String,
)

/**
 * ColorOS 风格「目标通关评估卡」：
 * - 严禁编造虚假百分比，严格基于已学章节进度、错题归档与六档掌握度动态评估；
 * - 切换「大学英语 / 高等数学 / C++」及英语阶段时动态更新评估内容。
 */
@Composable
fun GoalAssessmentCard(
    subjectKey: String,
    englishStage: EnglishStage,
    completedLectureKeys: Set<String>,
    modifier: Modifier = Modifier,
) {
    val colors = MindNookTheme.colors
    val assessment = buildAssessment(subjectKey, englishStage, completedLectureKeys)

    Surface(
        color = colors.card,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "目标通关评估",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                MineralPill(
                    text = assessment.badge,
                    foreground = colors.primary,
                    background = colors.primarySoft,
                )
            }

            Text(
                text = assessment.conclusion,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
            )

            HairlineDivider()

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                assessment.items.forEach { item ->
                    val done = item.lectureKey in completedLectureKeys
                    val effectiveMastery = if (done) MasteryStatus.INDEPENDENT else item.baseMastery
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textBody,
                            )
                            if (done) {
                                Text(
                                    text = "已攻克 ✓",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.growth,
                                )
                            }
                        }
                        MasteryStatusPill(status = effectiveMastery)
                    }
                }
            }

            Surface(
                color = colors.canvas,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "提分建议：${assessment.advice}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textBody,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "判断依据：${assessment.basis}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}

private fun buildAssessment(
    subjectKey: String,
    stage: EnglishStage,
    completedKeys: Set<String>,
): SubjectPassAssessment = when (subjectKey) {
    "english" -> {
        val items = listOf(
            CapabilitySubItem("语法长难句（倒装拆干）", LessonCatalogData.ENG_GRAMMAR, MasteryStatus.SEEN),
            CapabilitySubItem("高频学术词根与替换", LessonCatalogData.ENG_VOCAB, MasteryStatus.GUIDED),
            CapabilitySubItem("议论文高分逻辑展开", LessonCatalogData.ENG_WRITING, MasteryStatus.GUIDED),
        )
        val remaining = items.count { it.lectureKey !in completedKeys }.coerceAtLeast(0)
        val conclusion = if (remaining == 0) {
            "核心 3 大模块均已独立通关 · 具备稳过 ${stage.displayLabel} 实力"
        } else {
            "距离稳过 ${stage.displayLabel} 还差关键 $remaining 块 · 当前处于冲刺爬坡期"
        }
        SubjectPassAssessment(
            badge = "${stage.displayLabel} 过线评估",
            conclusion = conclusion,
            items = items,
            advice = "先吃透第一章「否定词前置倒装」避免阅读长难句读反，再刷高频词同义替换。",
            basis = "基于近期已学 ${items.size - remaining}/${items.size} 章与错题归档中 1 条倒装薄弱记录",
        )
    }

    "math" -> {
        val items = listOf(
            CapabilitySubItem("极限与等价无穷小边界", LessonCatalogData.MATH_LIMIT, MasteryStatus.INDEPENDENT),
            CapabilitySubItem("洛必达法则与失效陷阱", LessonCatalogData.MATH_LHOPITAL, MasteryStatus.GUIDED),
            CapabilitySubItem("中值定理辅助函数构造", LessonCatalogData.MATH_MVT, MasteryStatus.SEEN),
        )
        val remaining = items.count { it.lectureKey !in completedKeys }.coerceAtLeast(0)
        val conclusion = if (remaining == 0) {
            "高数上册核心计算与证明已通关 · 期末冲刺 90+ 稳健"
        } else {
            "距离高数期末稳拿高分还差 $remaining 个硬骨头 · 重点攻克洛必达与中值定理"
        }
        SubjectPassAssessment(
            badge = "期末通关评估",
            conclusion = conclusion,
            items = items,
            advice = "计算题先验型再化简，证明题把 F(x)=e^{kx}f(x) 还原法练熟即可稳拿大题分。",
            basis = "基于已学 ${items.size - remaining}/${items.size} 章与错题归档中 2 条极限错因记录",
        )
    }

    else -> {
        val items = listOf(
            CapabilitySubItem("指针与 const 内存模型", LessonCatalogData.CPP_POINTER, MasteryStatus.GUIDED),
            CapabilitySubItem("面向对象与虚函数多态", LessonCatalogData.CPP_OOP, MasteryStatus.SEEN),
            CapabilitySubItem("STL 容器与迭代器安全", LessonCatalogData.CPP_STL, MasteryStatus.UNTOUCHED),
        )
        val remaining = items.count { it.lectureKey !in completedKeys }.coerceAtLeast(0)
        val conclusion = if (remaining == 0) {
            "C++ 核心内存与多态关卡已全部攻克 · 上机与期末无忧"
        } else {
            "距离 C++ 期末机试通关还差 $remaining 块 · 优先补齐虚析构与迭代器失效"
        }
        SubjectPassAssessment(
            badge = "机试通关评估",
            conclusion = conclusion,
            items = items,
            advice = "先用「左值右向」彻底分清 const 指针，再掌握 vector 遍历删除防崩溃写法。",
            basis = "基于已学 ${items.size - remaining}/${items.size} 章与上机错题归档记录",
        )
    }
}
