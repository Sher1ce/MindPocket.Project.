package cn.mindnook.mobile.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 4 步冷启动建档、今日首页聚合、TodayIntent 与六档掌握度契约。
 * 1:1 翻译自 `frontend/src/api/types/home.ts` 与 `knowledge.ts`。
 */
@Serializable
enum class OnboardingState {
    @SerialName("pending") PENDING,
    @SerialName("completed") COMPLETED,
    @SerialName("skipped") SKIPPED,
}

/** 通识学科「英语」当前阶段枚举，前端折叠下拉切换轨道。 */
@Serializable
enum class EnglishStage(val displayLabel: String) {
    @SerialName("cet4") CET4("CET-4"),
    @SerialName("cet6") CET6("CET-6"),
    @SerialName("kaoyan") KAOYAN("考研英语"),
    @SerialName("ielts") IELTS("雅思"),
    @SerialName("toefl") TOEFL("托福"),
}

@Serializable
enum class OnboardingGoalType(val displayLabel: String) {
    @SerialName("final_sprint") FINAL_SPRINT("期末冲刺"),
    @SerialName("kaoyan") KAOYAN("考研备考"),
    @SerialName("certificate") CERTIFICATE("考证通关"),
    @SerialName("daily") DAILY("日常稳步巩固"),
}

@Serializable
enum class BaselineLevel(val displayLabel: String) {
    @SerialName("beginner") BEGINNER("零基础起步"),
    @SerialName("intermediate") INTERMEDIATE("有基础需梳理"),
    @SerialName("solid") SOLID("基础较扎实"),
    @SerialName("advanced") ADVANCED("冲刺拔高"),
}

@Serializable
enum class TeachingPreference(val displayLabel: String) {
    @SerialName("examples_first") EXAMPLES_FIRST("先看例题再总结"),
    @SerialName("principles_first") PRINCIPLES_FIRST("先讲原理再做题"),
    @SerialName("guided") GUIDED("苏格拉底引导提问"),
}

@Serializable
enum class MineralTone {
    @SerialName("accent") ACCENT,
    @SerialName("jade") JADE,
    @SerialName("amber") AMBER,
    @SerialName("cinnabar") CINNABAR,
}

/**
 * 六档掌握度枚举（项目核心铁律：只允许使用六档状态，严禁前端自编百分比）。
 * 1:1 对齐 `frontend/src/api/types/knowledge.ts` `MasteryStatus`。
 */
@Serializable
enum class MasteryStatus(val label: String, val tierIndex: Int) {
    @SerialName("没接触过") UNTOUCHED("没接触过", 0),
    @SerialName("见过") SEEN("见过", 1),
    @SerialName("能跟做") GUIDED("能跟做", 2),
    @SerialName("能独立做") INDEPENDENT("能独立做", 3),
    @SerialName("熟练稳定") STABLE("熟练稳定", 4),
    @SerialName("能讲明白") CAN_TEACH("能讲明白", 5);

    companion object {
        /** 兼容后端旧五级理解状态与六档中文值，统一归一化为六档。 */
        fun fromRaw(raw: String?): MasteryStatus = when (raw?.trim()) {
            "没接触过", "未接触" -> UNTOUCHED
            "见过", "初步理解" -> SEEN
            "能跟做", "掌握中" -> GUIDED
            "能独立做", "基本掌握" -> INDEPENDENT
            "熟练稳定", "熟练掌握" -> STABLE
            "能讲明白" -> CAN_TEACH
            else -> UNTOUCHED
        }
    }
}

@Serializable
data class OnboardingSubjectInput(
    @SerialName("name") val name: String,
    @SerialName("code") val code: String? = null,
    @SerialName("is_general") val isGeneral: Boolean = false,
    @SerialName("english_stage") val englishStage: EnglishStage? = null,
)

@Serializable
data class OnboardingProfileSnapshot(
    @SerialName("grade") val grade: String = "",
    @SerialName("major") val major: String = "",
    @SerialName("subjects") val subjects: List<OnboardingSubjectInput> = emptyList(),
    @SerialName("english_stage") val englishStage: EnglishStage? = null,
    @SerialName("goal_type") val goalType: OnboardingGoalType = OnboardingGoalType.DAILY,
    @SerialName("goal_label") val goalLabel: String? = null,
    @SerialName("target_date") val targetDate: String? = null,
    @SerialName("baseline_level") val baselineLevel: BaselineLevel = BaselineLevel.INTERMEDIATE,
    @SerialName("daily_budget_minutes") val dailyBudgetMinutes: Int = 30,
    @SerialName("teaching_preference") val teachingPreference: TeachingPreference = TeachingPreference.EXAMPLES_FIRST,
)

@Serializable
data class OnboardingStatusResponse(
    @SerialName("status") val status: OnboardingState = OnboardingState.PENDING,
    @SerialName("completed_at") val completedAt: String? = null,
    @SerialName("skipped_at") val skippedAt: String? = null,
    @SerialName("profile") val profile: OnboardingProfileSnapshot? = null,
    @SerialName("recommended_subjects") val recommendedSubjects: List<String> = emptyList(),
)

@Serializable
data class OnboardingSubmitPayload(
    @SerialName("action") val action: String? = "complete",
    @SerialName("grade") val grade: String? = null,
    @SerialName("major") val major: String? = null,
    @SerialName("subjects") val subjects: List<OnboardingSubjectInput>? = null,
    @SerialName("english_stage") val englishStage: EnglishStage? = null,
    @SerialName("goal_type") val goalType: OnboardingGoalType? = null,
    @SerialName("goal_label") val goalLabel: String? = null,
    @SerialName("target_date") val targetDate: String? = null,
    @SerialName("baseline_level") val baselineLevel: BaselineLevel? = null,
    @SerialName("daily_budget_minutes") val dailyBudgetMinutes: Int? = null,
    @SerialName("teaching_preference") val teachingPreference: TeachingPreference? = null,
)

@Serializable
data class OnboardingSubmitResponse(
    @SerialName("status") val status: OnboardingState = OnboardingState.COMPLETED,
    @SerialName("profile") val profile: OnboardingProfileSnapshot? = null,
    @SerialName("created_subject_ids") val createdSubjectIds: List<String> = emptyList(),
)

@Serializable
data class TodayIntent(
    @SerialName("date") val date: String? = null,
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("goal") val goal: String? = null,
    @SerialName("daily_budget_minutes") val dailyBudgetMinutes: Int = 30,
    @SerialName("mode") val mode: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class TodayIntentUpdate(
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("goal") val goal: String? = null,
    @SerialName("daily_budget_minutes") val dailyBudgetMinutes: Int? = null,
    @SerialName("mode") val mode: String? = null,
)

@Serializable
data class MasteryTransition(
    @SerialName("from_label") val fromLabel: String,
    @SerialName("from_tone") val fromTone: String = "amber",
    @SerialName("to_label") val toLabel: String,
    @SerialName("to_tone") val toTone: String = "jade",
    @SerialName("source_note") val sourceNote: String? = null,
)

@Serializable
data class HomeRecommendation(
    @SerialName("id") val id: String,
    @SerialName("tag_label") val tagLabel: String = "今日首要",
    @SerialName("tag_tone") val tagTone: MineralTone = MineralTone.AMBER,
    @SerialName("title") val title: String,
    @SerialName("reason") val reason: String,
    @SerialName("action_label") val actionLabel: String = "开始针对性学习",
    @SerialName("action_href") val actionHref: String = "/courses",
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("knowledge_point_name") val knowledgePointName: String? = null,
    @SerialName("mastery_transition") val masteryTransition: MasteryTransition? = null,
    @SerialName("ask_why_prompt") val askWhyPrompt: String = "",
    @SerialName("alternative_index") val alternativeIndex: Int = 0,
    @SerialName("alternatives_total") val alternativesTotal: Int = 1,
)

@Serializable
data class HomeProfileSelfReported(
    @SerialName("goal_label") val goalLabel: String = "日常稳步巩固",
    @SerialName("target_date") val targetDate: String? = null,
    @SerialName("days_left") val daysLeft: Int? = null,
    @SerialName("teaching_preference_label") val teachingPreferenceLabel: String = "先看例题再总结",
    @SerialName("daily_budget_minutes") val dailyBudgetMinutes: Int = 30,
    @SerialName("baseline_label") val baselineLabel: String? = null,
)

@Serializable
data class HomeProfileEvidence(
    @SerialName("due_retest_count") val dueRetestCount: Int = 0,
    @SerialName("recent_promotion_count") val recentPromotionCount: Int = 0,
    @SerialName("weak_points") val weakPoints: List<String> = emptyList(),
    @SerialName("recent_promotions") val recentPromotions: List<String> = emptyList(),
)

@Serializable
data class HomeProfileSummary(
    @SerialName("self_reported") val selfReported: HomeProfileSelfReported = HomeProfileSelfReported(),
    @SerialName("evidence") val evidence: HomeProfileEvidence = HomeProfileEvidence(),
)

@Serializable
data class HomeSubjectItem(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("track_label") val trackLabel: String? = null,
    @SerialName("english_stage") val englishStage: EnglishStage? = null,
    @SerialName("is_general") val isGeneral: Boolean = false,
    @SerialName("tone") val tone: MineralTone = MineralTone.ACCENT,
    @SerialName("course_count") val courseCount: Int = 0,
    @SerialName("due_count") val dueCount: Int = 0,
)

@Serializable
data class HomeCourseCard(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("subject_id") val subjectId: String? = null,
    @SerialName("subject_name") val subjectName: String? = null,
    @SerialName("progress_percent") val progressPercent: Int = 0,
    @SerialName("completed_lessons") val completedLessons: Int = 0,
    @SerialName("total_lessons") val totalLessons: Int = 0,
    @SerialName("next_lesson_title") val nextLessonTitle: String? = null,
    @SerialName("href") val href: String = "",
    @SerialName("tone") val tone: MineralTone = MineralTone.ACCENT,
)

@Serializable
data class HomeGreeting(
    @SerialName("headline") val headline: String = "今天学什么？",
    @SerialName("subtitle") val subtitle: String? = null,
    @SerialName("countdown_label") val countdownLabel: String? = null,
    @SerialName("days_left") val daysLeft: Int? = null,
)

/** 今日首页聚合契约，1:1 对齐 `GET /api/home` 返回体 `HomePayload`。 */
@Serializable
data class HomeDashboard(
    @SerialName("onboarding_status") val onboardingStatus: OnboardingState = OnboardingState.COMPLETED,
    @SerialName("greeting") val greeting: HomeGreeting = HomeGreeting(),
    @SerialName("today_intent") val todayIntent: TodayIntent = TodayIntent(),
    @SerialName("recommendation") val recommendation: HomeRecommendation? = null,
    @SerialName("profile_summary") val profileSummary: HomeProfileSummary = HomeProfileSummary(),
    @SerialName("subjects") val subjects: List<HomeSubjectItem> = emptyList(),
    @SerialName("courses") val courses: List<HomeCourseCard> = emptyList(),
    @SerialName("tool_order") val toolOrder: List<String> = emptyList(),
    @SerialName("degraded") val degraded: Boolean = false,
)
