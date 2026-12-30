package cn.mindnook.mobile.ui.screens.notebook

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.ConnectionMode
import cn.mindnook.mobile.data.memory.LocalMemoryDatabase
import cn.mindnook.mobile.data.memory.LocalMemoryEngine
import cn.mindnook.mobile.data.memory.MemoryEntry
import cn.mindnook.mobile.data.memory.MemoryKind
import cn.mindnook.mobile.data.memory.MemorySource
import cn.mindnook.mobile.data.network.DirectLlmClient
import cn.mindnook.mobile.data.network.DirectLlmEvent
import cn.mindnook.mobile.data.network.DirectLlmMessage
import cn.mindnook.mobile.data.repository.MindNookRepository
import cn.mindnook.mobile.model.MasteryStatus
import cn.mindnook.mobile.ui.components.HairlineDivider
import cn.mindnook.mobile.ui.components.MasteryStatusPill
import cn.mindnook.mobile.ui.components.MineralPill
import cn.mindnook.mobile.ui.components.isReducedMotionEnabled
import cn.mindnook.mobile.ui.components.mnPressScale
import cn.mindnook.mobile.ui.components.rememberMindNookHaptics
import cn.mindnook.mobile.ui.state.SubjectSpace
import cn.mindnook.mobile.ui.theme.MindNookTheme
import cn.mindnook.mobile.ui.theme.TABULAR_NUMBERS
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 单次反向教学评估结果（可回写至学习报告的真实表达与低提示证据）。 */
data class ReverseTeachingEvaluation(
    val topicId: String,
    val topicTitle: String,
    val subjectLabel: String,
    val verdict: MasteryStatus,
    val coveredConcepts: List<String>,
    val missingConcepts: List<String>,
    val detectedMisconceptions: List<String>,
    val roundsCompleted: Int,
    val summary: String,
    val modeLabel: String,
)

/**
 * 本地记忆引擎解析器：优先使用调用方传入的 [MindNookRepository.localMemoryEngine]，
 * 兼容旧无参调用时自动回落至同一份持久化 SQLite 数据库（`mindnook_local_memory.db`），确保杀进程不丢证据。
 */
internal object FallbackLocalMemoryEngineHolder {
    @Volatile
    private var fallbackEngine: LocalMemoryEngine? = null

    fun resolve(repository: MindNookRepository?, context: Context): LocalMemoryEngine {
        if (repository != null) return repository.localMemoryEngine
        val cached = fallbackEngine
        if (cached != null) return cached
        return synchronized(this) {
            fallbackEngine ?: LocalMemoryEngine(
                LocalMemoryDatabase(context.applicationContext),
            ).also { fallbackEngine = it }
        }
    }
}

/** 运行期轻量「讲给我听」证据记录库（与 LocalMemoryEngine SQLite 双向同步，供学习报告与知识地图实时读取）。 */
object ReverseTeachingSessionStore {
    private val _records = MutableStateFlow<List<ReverseTeachingEvaluation>>(emptyList())
    val records: StateFlow<List<ReverseTeachingEvaluation>> = _records.asStateFlow()

    @Volatile
    private var syncedMode: ConnectionMode? = null

    fun record(evaluation: ReverseTeachingEvaluation) {
        val current = _records.value.filterNot { it.topicId == evaluation.topicId }
        _records.value = listOf(evaluation) + current
    }

    internal fun syncFromLocalMemory(profileMode: ConnectionMode, entries: List<MemoryEntry>) {
        val persisted = entries
            .filter { it.source == MemorySource.REVERSE_TEACHING }
            .mapNotNull { entry ->
                val topicId = entry.scopeId?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val topic = ReverseTopicCatalog.topics.firstOrNull { it.id == topicId } ?: return@mapNotNull null
                val verdict = when (entry.kind) {
                    MemoryKind.MASTERED_FACT -> MasteryStatus.CAN_TEACH
                    MemoryKind.WEAK_POINT -> MasteryStatus.GUIDED
                    else -> return@mapNotNull null
                }
                ReverseTeachingEvaluation(
                    topicId = topic.id,
                    topicTitle = topic.title,
                    subjectLabel = topic.subjectLabel,
                    verdict = verdict,
                    coveredConcepts = if (verdict == MasteryStatus.CAN_TEACH) {
                        topic.concepts.map { it.label }
                    } else {
                        emptyList()
                    },
                    missingConcepts = emptyList(),
                    detectedMisconceptions = emptyList(),
                    roundsCompleted = entry.evidenceCount.coerceAtLeast(1),
                    summary = entry.content,
                    modeLabel = "本地学习记忆",
                )
            }

        if (syncedMode != profileMode) {
            syncedMode = profileMode
            _records.value = persisted.distinctBy { it.topicId }
            return
        }

        if (persisted.isEmpty()) return
        val existingIds = _records.value.map { it.topicId }.toSet()
        val missing = persisted.filterNot { it.topicId in existingIds }.distinctBy { it.topicId }
        if (missing.isNotEmpty()) {
            _records.value = _records.value + missing
        }
    }
}

/** 根据当前笔记本学科匹配最相关的反向教学高频考点。 */
fun defaultReverseTeachingTopicForNotebook(notebookId: String): String = when (notebookId) {
    SubjectSpace.ID_CPP -> ReverseTopicCatalog.TOPIC_BINARY_SEARCH
    SubjectSpace.ID_MATH -> ReverseTopicCatalog.TOPIC_LHOPITAL
    else -> ReverseTopicCatalog.TOPIC_LIMIT_VALUE
}

private data class ConceptCheckRule(
    val label: String,
    val keywords: List<String>,
)

private data class MisconceptionRule(
    val label: String,
    val triggerKeywords: List<String>,
    val safeNegationKeywords: List<String>,
    val counterQuestion: String,
)

private data class ReverseTeachingTopic(
    val id: String,
    val subjectId: String,
    val title: String,
    val subjectLabel: String,
    val difficultyHint: String,
    val openingStudentMessage: String,
    val round1Starters: List<String>,
    val round2Starters: List<String>,
    val concepts: List<ConceptCheckRule>,
    val misconceptions: List<MisconceptionRule>,
    val counterexampleFollowUp: String,
    val closingChallengeFollowUp: String,
    val llmSystemPrompt: String,
)

private object ReverseTopicCatalog {
    const val TOPIC_LIMIT_VALUE = "limit_vs_value"
    const val TOPIC_LHOPITAL = "lhopital_conditions"
    const val TOPIC_BINARY_SEARCH = "binary_search_bounds"

    val topics: List<ReverseTeachingTopic> = listOf(
        ReverseTeachingTopic(
            id = TOPIC_LIMIT_VALUE,
            subjectId = SubjectSpace.ID_MATH,
            title = "函数极限与函数值",
            subjectLabel = "高等数学",
            difficultyHint = "高频概念混淆",
            openingStudentMessage = "老师，我一直搞不懂：求 x→1 时 (x²-1)/(x-1) 的极限，x=1 时分母明明是 0 没有定义，书上为什么还说极限等于 2 呀？极限不就是把 x=1 代进去算出来的函数值吗？",
            round1Starters = listOf(
                "极限看的是 x 在去心邻域内无限逼近 1 的趋势，和 x=1 处有没有定义无关",
                "x≠1 时可约分成 x+1，所以趋近于 2，不是直接代入求 f(1)",
            ),
            round2Starters = listOf(
                "即使强行规定 f(1)=100，极限仍是 2；但若左右极限不相等，极限就不存在",
                "只有函数在该点连续时极限才等于函数值，这是特例不是极限的定义",
            ),
            concepts = listOf(
                ConceptCheckRule(
                    label = "去心邻域的逼近趋势（x 趋近但不等于 x₀）",
                    keywords = listOf("去心", "邻域", "趋近", "逼近", "接近", "不等于", "x≠", "过程", "趋势"),
                ),
                ConceptCheckRule(
                    label = "极限存在与该点函数值有无定义无关",
                    keywords = listOf("无关", "没关系", "没有关系", "无定义", "有没有定义", "不看", "f(1)", "100", "改值"),
                ),
                ConceptCheckRule(
                    label = "左右极限必须同时存在且相等",
                    keywords = listOf("左极限", "右极限", "左右", "两侧", "两边", "相等", "一致"),
                ),
                ConceptCheckRule(
                    label = "连续性才是「极限 = 函数值」的充分条件",
                    keywords = listOf("连续", "间断", "可去", "特例", "约分", "化简"),
                ),
            ),
            misconceptions = misconceptionRules(),
            counterexampleFollowUp = "哦我好像抓到关键了！那老师我再追问一个反例：如果我给这个函数强行补一个定义 f(1)=100，x→1 时的极限会跟着变成 100 吗？另外，如果左边逼近 2、右边逼近 3，极限还存在吗？",
            closingChallengeFollowUp = "听完我彻底不把极限和函数值混在一起了！最后帮我收个口：那什么时候才可以放心把 x₀ 直接代入算出极限呢？",
            llmSystemPrompt = "你是 MindPocket 里的「有疑惑的大学学弟/学妹」，用户现在扮演老师给你讲解「函数极限与函数值的区别」。规则：1）始终用自然诚恳的学生口吻，每次回复控制在 65-110 字；2）先复述老师讲对的点，再针对老师没讲透的边界（如强行改 f(1)=100、左右极限不相等、连续才是特例）抛出一个具体反例追问；3）严禁自己长篇大论科普或直接给出标准答案，要引导老师讲透。",
        ),
        ReverseTeachingTopic(
            id = TOPIC_LHOPITAL,
            subjectId = SubjectSpace.ID_MATH,
            title = "洛必达法则条件",
            subjectLabel = "高等数学",
            difficultyHint = "期末易踩陷阱",
            openingStudentMessage = "老师，我做 lim(x→∞) (x+sin x)/x 时直接上下求导变成 1+cos x，因为 cos x 震荡没极限，我就写了「原极限不存在」，结果全扣分了…洛必达法则到底什么时候能用、什么时候会失效呀？",
            round1Starters = listOf(
                "洛必达只是充分条件：导数比震荡只说明法则失效，不能推原极限不存在，应拆成 1+(sin x)/x 得 1",
                "使用前必须满足 0/0 或 ∞/∞ 型、去心邻域可导且分母导数非零，以及导数比极限存在",
            ),
            round2Starters = listOf(
                "非未定式绝不能继续求导；0·∞ 或 ∞-∞ 型必须先通分或取倒数化成 0/0 或 ∞/∞ 型",
                "每次连续求导前都得重新验型，发现震荡或死循环要立刻止损改用拆项或等价替换",
            ),
            concepts = listOf(
                ConceptCheckRule(
                    label = "必须是 0/0 或 ∞/∞ 型未定式（其他型先转化）",
                    keywords = listOf("0/0", "∞/∞", "未定式", "验型", "转化", "通分", "倒数", "对数"),
                ),
                ConceptCheckRule(
                    label = "去心邻域内可导且分母导数不为 0",
                    keywords = listOf("可导", "分母", "g'(x)", "不为0", "不为 0", "非零", "邻域"),
                ),
                ConceptCheckRule(
                    label = "单向充分条件（导数比震荡不推原极限不存在）",
                    keywords = listOf("充分", "单向", "失效", "震荡", "不能反推", "推不出", "不代表", "存在"),
                ),
                ConceptCheckRule(
                    label = "失效时退回原式拆项 / 有界性 / 等价替换",
                    keywords = listOf("拆项", "拆开", "1+", "有界", "夹逼", "同除", "等价", "泰勒", "止损"),
                ),
            ),
            misconceptions = listOf(
                MisconceptionRule(
                    label = "误将导数比不存在等同于原极限不存在",
                    triggerKeywords = listOf("所以原极限不存在", "导数不存在原极限就不存在"),
                    safeNegationKeywords = listOf("不能", "不是", "不代表", "推不出", "失效"),
                    counterQuestion = "等等老师，如果原极限真不存在，那把 (x+sin x)/x 拆成 1 + (sin x)/x 后为什么极限明明等于 1 呀？",
                ),
            ),
            counterexampleFollowUp = "原来震荡只是「这条路走不通」！那老师追问两个实战坑：如果连续求导一次后发现式子变成 (1+x)/(2+x) 已经不是 0/0 型了，还能接着求导吗？遇到 0·∞ 型又该怎么处理？",
            closingChallengeFollowUp = "太清晰了！最后考考我理解得对不对：也就是说以后做未定式极限，动笔求导前我最应该先做哪一步检查？",
            llmSystemPrompt = "你是 MindPocket 里的「有疑惑的大学学弟/学妹」，用户现在扮演老师给你讲解「洛必达法则的适用条件与失效陷阱」。规则：1）保持自然谦虚的学生语气，每次回复 65-110 字；2）针对老师的讲解，追问一个具体反例（例如非未定式继续求导会算错、0·∞ 需转化、导数比震荡≠原极限不存在）；3）绝不抢答替老师总结标准答案。",
        ),
        ReverseTeachingTopic(
            id = TOPIC_BINARY_SEARCH,
            subjectId = SubjectSpace.ID_CPP,
            title = "二分查找边界",
            subjectLabel = "数据结构 / C++",
            difficultyHint = "机试高频死循环",
            openingStudentMessage = "老师，我写二分查找每次都在 while(left <= right) 和 while(left < right) 之间抓瞎，不是死循环就是漏掉最后一个元素！你能不能用「搜索区间」帮我讲清边界怎么配对？",
            round1Starters = listOf(
                "先定循环不变量：左闭右闭 [left, right] 时 left==right 仍有意义，所以 while(left<=right) 且更新 mid-1 / mid+1",
                "只要每次把检查过的 mid 严格排除出下一轮区间，区间长度必缩小，绝不会死循环",
            ),
            round2Starters = listOf(
                "闭区间如果误写 right=mid，只剩 1 个元素时会死循环；左闭右开 [left, right) 才配 while(left<right) 和 right=mid",
                "同时建议写 mid = left + (right - left) / 2 防止 (left+right) 整数溢出",
            ),
            concepts = listOf(
                ConceptCheckRule(
                    label = "明确循环不变量（闭区间 vs 左闭右开）",
                    keywords = listOf("不变量", "区间", "闭区间", "左闭右闭", "左闭右开", "[left"),
                ),
                ConceptCheckRule(
                    label = "左闭右闭 [left, right] 配 <= 与 mid±1",
                    keywords = listOf("<=", "mid-1", "mid - 1", "mid+1", "mid + 1", "mid±1", "相等", "合法"),
                ),
                ConceptCheckRule(
                    label = "左闭右开 [left, right) 配 < 与 right = mid",
                    keywords = listOf("右开", "right=mid", "right = mid", "不包含", "left<right", "left < right"),
                ),
                ConceptCheckRule(
                    label = "区间严格收敛防死循环（及 mid 防溢出）",
                    keywords = listOf("死循环", "缩小", "排除", "收敛", "溢出", "right - left", "right-left", "只剩"),
                ),
            ),
            misconceptions = listOf(
                MisconceptionRule(
                    label = "混用闭区间条件与开区间更新方式",
                    triggerKeywords = listOf("闭区间写 right=mid", "left<=right 配 right=mid"),
                    safeNegationKeywords = listOf("死循环", "不能", "错", "误写", "不行", "如果"),
                    counterQuestion = "老师我带入试了下：当数组只剩 1 个元素 left=0, right=0 且目标比它小时，如果 while(left<=right) 里写 right=mid，岂不是一直停在 0 死循环了？",
                ),
            ),
            counterexampleFollowUp = "用区间定义瞬间通透了！那老师我举个反例验证下：如果我定的是左闭右闭 [left, right]，但手滑把 right 更新写成了 right = mid，是不是在只剩 1 个元素时会死循环？那左闭右开 [left, right) 又该怎么配对呢？",
            closingChallengeFollowUp = "彻底懂了！顺便请教一个工程小坑：计算 mid 时直接写 (left + right) / 2 在超大数组里会出什么问题呀？",
            llmSystemPrompt = "你是 MindPocket 里的「有疑惑的计科学弟/学妹」，用户现在扮演老师给你讲解「二分查找的边界条件与区间不变量」。规则：1）保持真诚好奇的学生口吻，每次回复 65-110 字；2）根据老师的回答，用具体边界反例追问（如 [left, right] 写 right=mid 的死循环、[left, right) 如何配对、mid 溢出）；3）不要自己代答标准结论，让老师把边界讲透。",
        ),
    )

    fun byId(topicId: String?): ReverseTeachingTopic =
        topics.firstOrNull { it.id == topicId } ?: topics.first()
}

private fun misconceptionRules(): List<MisconceptionRule> = listOf(
    MisconceptionRule(
        label = "未说明连续前提而认为极限等于直接代入函数值",
        triggerKeywords = listOf("直接代入", "就是函数值", "带进去算"),
        safeNegationKeywords = listOf("不能", "不是", "无关", "只有", "连续", "并非"),
        counterQuestion = "可是老师，如果极限就是直接代入，那 (x²-1)/(x-1) 在 x=1 处分母是 0 根本算不出来，为什么它的极限还是 2 呢？",
    ),
)

private data class ReverseChatBubble(
    val id: String,
    val isTeacher: Boolean,
    val content: String,
    val tag: String? = null,
    val isStreaming: Boolean = false,
)

/**
 * 「讲给我听」独立弹窗（书院纸墨 × 矿物四色）：
 * - 支持 3 个高频考点：`函数极限与函数值`、`洛必达法则条件`、`二分查找边界`；
 * - 双模无缝运行，并在完成评估时通过 `LocalMemoryEngine.recordReverseTeachingOutcome(...)` 真实持久化至本地 SQLite。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReverseTeachingSheet(
    initialTopicId: String? = null,
    repository: MindNookRepository? = null,
    onDismiss: () -> Unit,
    onCompleted: ((ReverseTeachingEvaluation) -> Unit)? = null,
) {
    val colors = MindNookTheme.colors
    val context = LocalContext.current
    val reducedMotion = isReducedMotionEnabled()
    val haptics = rememberMindNookHaptics()
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val memoryEngine = remember(repository, context) {
        FallbackLocalMemoryEngineHolder.resolve(repository, context)
    }

    val runtimeConfig by AppConfig.configFlow.collectAsState()
    val isDirectConfigured = runtimeConfig.connectionMode == ConnectionMode.DIRECT_LLM &&
        runtimeConfig.directApiKey.isNotBlank()

    LaunchedEffect(memoryEngine, runtimeConfig.connectionMode) {
        val persisted = withContext(Dispatchers.IO) {
            runCatching { memoryEngine.list(profileMode = runtimeConfig.connectionMode) }.getOrDefault(emptyList())
        }
        ReverseTeachingSessionStore.syncFromLocalMemory(runtimeConfig.connectionMode, persisted)
    }

    var selectedTopicId by remember(initialTopicId) {
        mutableStateOf(ReverseTopicCatalog.byId(initialTopicId).id)
    }
    val topic = remember(selectedTopicId) { ReverseTopicCatalog.byId(selectedTopicId) }

    var forceOfflineFallback by remember(selectedTopicId, runtimeConfig.connectionMode) {
        mutableStateOf(false)
    }
    val useDirectLlm = isDirectConfigured && !forceOfflineFallback

    var sessionNonce by remember(selectedTopicId) { mutableStateOf(System.currentTimeMillis()) }
    var messages by remember(selectedTopicId) {
        mutableStateOf(
            listOf(
                ReverseChatBubble(
                    id = "open_${topic.id}",
                    isTeacher = false,
                    content = topic.openingStudentMessage,
                    tag = "提问",
                ),
            ),
        )
    }
    var teacherInput by remember(selectedTopicId) { mutableStateOf("") }
    var teacherRoundCount by remember(selectedTopicId) { mutableIntStateOf(0) }
    var isResponding by remember(selectedTopicId) { mutableStateOf(false) }
    var streamErrorBanner by remember(selectedTopicId) { mutableStateOf<String?>(null) }
    var evaluation by remember(selectedTopicId) { mutableStateOf<ReverseTeachingEvaluation?>(null) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            activeJob?.cancel()
        }
    }

    LaunchedEffect(messages.size, evaluation != null) {
        val targetIndex = (messages.size + if (evaluation != null) 1 else 0).coerceAtLeast(1) - 1
        runCatching { listState.animateScrollToItem(targetIndex) }
    }

    fun resetSession(nextTopicId: String = selectedTopicId) {
        activeJob?.cancel()
        activeJob = null
        isResponding = false
        streamErrorBanner = null
        evaluation = null
        teacherInput = ""
        teacherRoundCount = 0
        forceOfflineFallback = false
        selectedTopicId = nextTopicId
        val nextTopic = ReverseTopicCatalog.byId(nextTopicId)
        sessionNonce = System.currentTimeMillis()
        messages = listOf(
            ReverseChatBubble(
                id = "open_${nextTopic.id}_$sessionNonce",
                isTeacher = false,
                content = nextTopic.openingStudentMessage,
                tag = "提问",
            ),
        )
    }

    fun finalizeEvaluation(currentMessages: List<ReverseChatBubble>, rounds: Int) {
        val teacherTexts = currentMessages.filter { it.isTeacher }.map { it.content }
        val result = evaluateReverseTeaching(
            topic = topic,
            teacherUtterances = teacherTexts,
            roundsCompleted = rounds,
            modeLabel = if (useDirectLlm) "直连追问 · ${runtimeConfig.directModel}" else "离线追问",
        )
        evaluation = result
        haptics.confirm()
        ReverseTeachingSessionStore.record(result)
        val persistMode = runtimeConfig.connectionMode
        val dedupe = "rev_${sessionNonce}_${result.topicId}_$rounds"
        scope.launch(Dispatchers.IO) {
            runCatching {
                memoryEngine.recordReverseTeachingOutcome(
                    profileMode = persistMode,
                    subjectId = topic.subjectId,
                    topicKey = result.topicId,
                    topicTitle = result.topicTitle,
                    passedIndependently = result.verdict == MasteryStatus.CAN_TEACH,
                    missingConcepts = result.missingConcepts,
                    detectedMisconceptions = result.detectedMisconceptions,
                    summary = result.summary,
                    dedupeKey = dedupe,
                )
            }
        }
        onCompleted?.invoke(result)
    }

    fun runOfflineSocraticReply(
        updatedMessages: List<ReverseChatBubble>,
        nextRound: Int,
    ) {
        activeJob?.cancel()
        activeJob = scope.launch {
            isResponding = true
            try {
                if (!reducedMotion) delay(320L)
                val teacherTexts = updatedMessages.filter { it.isTeacher }.map { it.content }
                val socratic = buildOfflineSocraticReply(
                    topic = topic,
                    teacherUtterances = teacherTexts,
                    round = nextRound,
                )
                val studentMsg = ReverseChatBubble(
                    id = "student_${System.currentTimeMillis()}",
                    isTeacher = false,
                    content = socratic.replyText,
                    tag = socratic.tag,
                )
                val afterReply = updatedMessages + studentMsg
                messages = afterReply
                if (socratic.shouldProduceEvaluation) {
                    finalizeEvaluation(afterReply, nextRound)
                }
            } finally {
                isResponding = false
            }
        }
    }

    fun submitTeacherExplanation(rawText: String) {
        val clean = rawText.trim()
        if (clean.isEmpty() || isResponding) return
        streamErrorBanner = null
        teacherInput = ""

        val nextRound = teacherRoundCount + 1
        teacherRoundCount = nextRound
        val teacherBubble = ReverseChatBubble(
            id = "teacher_${System.currentTimeMillis()}",
            isTeacher = true,
            content = clean,
            tag = "第 $nextRound 轮讲解",
        )
        val afterTeacher = messages + teacherBubble
        messages = afterTeacher

        if (!useDirectLlm) {
            runOfflineSocraticReply(afterTeacher, nextRound)
            return
        }

        // 直连大模型模式：实时流式调用 DirectLlmClient.default.streamChat
        val streamingId = "student_stream_${System.currentTimeMillis()}"
        val placeholderTag = if (nextRound >= 2) "深度追问" else "反例追问"
        val withPlaceholder = afterTeacher + ReverseChatBubble(
            id = streamingId,
            isTeacher = false,
            content = "",
            tag = placeholderTag,
            isStreaming = true,
        )
        messages = withPlaceholder

        activeJob?.cancel()
        activeJob = scope.launch {
            isResponding = true
            val accumulated = StringBuilder()
            var streamFailed = false
            try {
                val memoryBlock = withContext(Dispatchers.IO) {
                    runCatching {
                        repository?.buildLocalMemoryContext(
                            subjectId = topic.subjectId,
                            userQuery = clean,
                            profileMode = runtimeConfig.connectionMode,
                        )?.promptBlock.orEmpty()
                    }.getOrDefault("")
                }
                val roundHint = if (nextRound >= 3) {
                    "这是第 3 轮，请简洁肯定老师讲明白的地方并指出 1 处最值得记住的边界要点，然后礼貌结束提问。"
                } else {
                    "这是第 $nextRound 轮，请先简短反馈再抛出一个具体的反例追问。"
                }
                val systemPrompt = buildString {
                    append(topic.llmSystemPrompt)
                    append(' ')
                    append(roundHint)
                    if (memoryBlock.isNotBlank()) {
                        append("\n\n")
                        append(memoryBlock)
                    }
                }
                val llmMessages = buildList {
                    add(DirectLlmMessage(role = "system", content = systemPrompt))
                    afterTeacher.forEach { bubble ->
                        add(
                            DirectLlmMessage(
                                role = if (bubble.isTeacher) "user" else "assistant",
                                content = bubble.content,
                            ),
                        )
                    }
                }

                DirectLlmClient.default.streamChat(runtimeConfig, llmMessages).collect { event ->
                    when (event) {
                        is DirectLlmEvent.Delta -> {
                            accumulated.append(event.text)
                            val snapshot = accumulated.toString()
                            messages = messages.map { item ->
                                if (item.id == streamingId) item.copy(content = snapshot) else item
                            }
                        }

                        is DirectLlmEvent.Done -> {
                            val finalContent = event.fullText.ifBlank { accumulated.toString() }.trim()
                            val finalized = messages.map { item ->
                                if (item.id == streamingId) {
                                    item.copy(
                                        content = finalContent.ifEmpty { "我听懂了核心思路，老师能再举一个反例帮我确认边界吗？" },
                                        isStreaming = false,
                                    )
                                } else {
                                    item
                                }
                            }
                            messages = finalized
                            val teacherTexts = finalized.filter { it.isTeacher }.map { it.content }
                            val hitCount = countCoveredConcepts(topic, teacherTexts)
                            if (nextRound >= 3 || (nextRound >= 2 && hitCount >= 3)) {
                                finalizeEvaluation(finalized, nextRound)
                            }
                        }

                        is DirectLlmEvent.Error -> {
                            streamFailed = true
                            val safeError = AppConfig.redactApiKey(event.message, runtimeConfig.directApiKey)
                            streamErrorBanner = "直连模型暂不可用（$safeError），已为你保留讲解记录，可一键切至离线苏格拉底引擎继续。"
                            messages = messages.filterNot { it.id == streamingId }
                        }
                    }
                }
            } catch (ce: CancellationException) {
                val partial = accumulated.toString().trim()
                messages = if (partial.isNotEmpty()) {
                    messages.map { item ->
                        if (item.id == streamingId) item.copy(content = "$partial（已停止生成）", isStreaming = false) else item
                    }
                } else {
                    messages.filterNot { it.id == streamingId }
                }
                throw ce
            } finally {
                isResponding = false
                if (!streamFailed) {
                    messages = messages.map { if (it.id == streamingId) it.copy(isStreaming = false) else it }
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            activeJob?.cancel()
            onDismiss()
        },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.canvas,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .imePadding()
                .navigationBarsPadding(),
        ) {
            // 1. 顶部标题栏 + 运行模式状态胶囊
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.amberSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RecordVoiceOver,
                            contentDescription = null,
                            tint = colors.amberInk,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "讲给我听",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (useDirectLlm) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(colors.growth),
                                )
                            }
                            Text(
                                text = "用自己的话讲一遍，我来追问。讲得通，才算真会。",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { resetSession(selectedTopicId) },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "重新开始本考点",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            activeJob?.cancel()
                            onDismiss()
                        },
                        modifier = Modifier.size(44.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "关闭",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 2. 三个高频考点切换胶囊
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReverseTopicCatalog.topics.forEach { candidate ->
                    val selected = candidate.id == selectedTopicId
                    Surface(
                        color = if (selected) colors.primary else colors.card,
                        shape = RoundedCornerShape(16.dp),
                        border = if (selected) null else BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .mnPressScale(pressedScale = 0.96f) {
                                if (!selected) resetSession(candidate.id)
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = candidate.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) colors.onPrimary else colors.textPrimary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 3. 考点信息轻条 + 进度计数
            Surface(
                color = colors.subtle,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${topic.subjectLabel} · ${topic.difficultyHint}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                    )
                    Text(
                        text = "讲解轮次 ${teacherRoundCount.coerceAtMost(3)}/3",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = TABULAR_NUMBERS,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = colors.primary,
                    )
                }
            }

            // 4. 直连异常脱敏提示 + 一键切离线引擎继续
            AnimatedVisibility(visible = streamErrorBanner != null) {
                streamErrorBanner?.let { errMsg ->
                    Surface(
                        color = colors.alertSoft,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, colors.alert.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = colors.alertInk,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = errMsg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.alertInk,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        forceOfflineFallback = true
                                        streamErrorBanner = null
                                        runOfflineSocraticReply(messages, teacherRoundCount.coerceAtLeast(1))
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primary,
                                        contentColor = colors.onPrimary,
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text("切至离线追问继续", style = MaterialTheme.typography.labelSmall)
                                }
                                TextButton(onClick = { streamErrorBanner = null }) {
                                    Text("忽略", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            HairlineDivider()

            // 5. 多轮反向教学对话区 + 反向教学评估卡
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(messages, key = { it.id }) { bubble ->
                    ReverseChatBubbleRow(bubble = bubble)
                }

                evaluation?.let { eval ->
                    item(key = "eval_${eval.topicId}_${eval.roundsCompleted}") {
                        ReverseTeachingEvaluationCard(
                            evaluation = eval,
                            onTryNextTopic = {
                                val list = ReverseTopicCatalog.topics
                                val curIdx = list.indexOfFirst { it.id == selectedTopicId }.coerceAtLeast(0)
                                val nextTopic = list[(curIdx + 1) % list.size]
                                resetSession(nextTopic.id)
                            },
                            onFinish = {
                                activeJob?.cancel()
                                onDismiss()
                            },
                        )
                    }
                }
            }

            // 6. 快捷教学思路提示胶囊（仅未结束且未输出中显示，便于演示与启发思路）
            if (evaluation == null) {
                val starters = if (teacherRoundCount == 0) topic.round1Starters else topic.round2Starters
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (teacherRoundCount == 0) "快速开讲思路（点选或自行输入）" else "反例回应思路（点选或自行输入）",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                        )
                        if (teacherRoundCount >= 2 && !isResponding) {
                            Text(
                                text = "生成评估卡 ›",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .mnPressScale(pressedScale = 0.96f) {
                                        finalizeEvaluation(messages, teacherRoundCount)
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        starters.forEach { chip ->
                            Surface(
                                color = colors.card,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier
                                    .widthIn(max = 260.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .mnPressScale(enabled = !isResponding, pressedScale = 0.97f) {
                                        submitTeacherExplanation(chip)
                                    },
                            ) {
                                Text(
                                    text = chip,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textBody,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }
            }

            HairlineDivider()

            // 7. 底部讲解输入栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.card)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = teacherInput,
                    onValueChange = { teacherInput = it },
                    placeholder = {
                        Text(
                            text = if (evaluation == null) {
                                "用自己的话讲一遍…"
                            } else {
                                "已生成讲授复盘，可继续补充或换一题"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    maxLines = 3,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.border,
                        focusedContainerColor = colors.canvas,
                        unfocusedContainerColor = colors.canvas,
                    ),
                    modifier = Modifier.weight(1f),
                )

                if (isResponding) {
                    Surface(
                        color = colors.alertSoft,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .mnPressScale {
                                activeJob?.cancel()
                                isResponding = false
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "停止生成",
                                tint = colors.alertInk,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                } else {
                    val canSend = teacherInput.isNotBlank()
                    Surface(
                        color = if (canSend) colors.primary else colors.subtle,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .mnPressScale(enabled = canSend) {
                                submitTeacherExplanation(teacherInput)
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "发送讲解",
                                tint = if (canSend) colors.onPrimary else colors.textSecondary,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReverseChatBubbleRow(
    bubble: ReverseChatBubble,
) {
    val colors = MindNookTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (bubble.isTeacher) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!bubble.isTeacher) {
            Box(
                modifier = Modifier
                    .padding(end = 8.dp, top = 2.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(colors.amberSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.School,
                    contentDescription = null,
                    tint = colors.amberInk,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        Surface(
            color = if (bubble.isTeacher) colors.primarySoft else colors.card,
            shape = RoundedCornerShape(
                topStart = if (bubble.isTeacher) 18.dp else 6.dp,
                topEnd = if (bubble.isTeacher) 6.dp else 18.dp,
                bottomStart = 18.dp,
                bottomEnd = 18.dp,
            ),
            border = BorderStroke(
                width = 1.dp,
                color = if (bubble.isTeacher) colors.primary.copy(alpha = 0.22f) else colors.border,
            ),
            modifier = Modifier.widthIn(max = 296.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                bubble.tag?.let { tagText ->
                    Text(
                        text = if (bubble.isStreaming) "$tagText · 思考中…" else tagText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (bubble.isTeacher) colors.primary else colors.amberInk,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Text(
                    text = bubble.content.ifEmpty { "正在整理追问思路…" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReverseTeachingEvaluationCard(
    evaluation: ReverseTeachingEvaluation,
    onTryNextTopic: () -> Unit,
    onFinish: () -> Unit,
) {
    val colors = MindNookTheme.colors
    val accentColor = when (evaluation.verdict) {
        MasteryStatus.CAN_TEACH -> colors.indigo
        MasteryStatus.STABLE, MasteryStatus.INDEPENDENT -> colors.growth
        else -> colors.amberInk
    }

    Surface(
        color = colors.card,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "讲授复盘",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                }
                MasteryStatusPill(status = evaluation.verdict)
            }

            Text(
                text = evaluation.summary,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textBody,
            )

            // 核心概念覆盖清单
            Surface(
                color = colors.subtle,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "讲授要点证据核验",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "覆盖 ${evaluation.coveredConcepts.size}/${evaluation.coveredConcepts.size + evaluation.missingConcepts.size} 项",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = TABULAR_NUMBERS,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = colors.primary,
                        )
                    }
                    evaluation.coveredConcepts.forEach { hit ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = colors.growth,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = hit,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary,
                            )
                        }
                    }
                    evaluation.missingConcepts.forEach { miss ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = colors.amberInk,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "待补强：$miss",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
            }

            if (evaluation.detectedMisconceptions.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    evaluation.detectedMisconceptions.forEach { trap ->
                        MineralPill(
                            text = "仍需注意：$trap",
                            foreground = colors.alertInk,
                            background = colors.alertSoft,
                        )
                    }
                }
            }

            Text(
                text = "已写入本地学习记忆（${evaluation.modeLabel}），重启不丢失",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onTryNextTopic,
                    border = BorderStroke(1.dp, colors.border),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp),
                ) {
                    Text("换一题讲", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                }
                Button(
                    onClick = onFinish,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.size(4.dp))
                    Text("收下记录", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

private data class OfflineSocraticResponse(
    val replyText: String,
    val tag: String,
    val shouldProduceEvaluation: Boolean,
)

private fun countCoveredConcepts(
    topic: ReverseTeachingTopic,
    teacherUtterances: List<String>,
): Int {
    val combined = teacherUtterances.joinToString("\n").lowercase()
    return topic.concepts.count { rule ->
        rule.keywords.any { kw -> combined.contains(kw.lowercase()) }
    }
}

private fun buildOfflineSocraticReply(
    topic: ReverseTeachingTopic,
    teacherUtterances: List<String>,
    round: Int,
): OfflineSocraticResponse {
    val latest = teacherUtterances.lastOrNull().orEmpty().lowercase()
    val combined = teacherUtterances.joinToString("\n").lowercase()

    // 1. 优先检测是否触发了典型概念误区
    val hitTrap = topic.misconceptions.firstOrNull { trap ->
        val triggered = trap.triggerKeywords.any { latest.contains(it.lowercase()) }
        val negated = trap.safeNegationKeywords.any { latest.contains(it.lowercase()) }
        triggered && !negated
    }
    if (hitTrap != null && round < 3) {
        return OfflineSocraticResponse(
            replyText = hitTrap.counterQuestion,
            tag = "反例质疑",
            shouldProduceEvaluation = false,
        )
    }

    val covered = topic.concepts.filter { rule ->
        rule.keywords.any { combined.contains(it.lowercase()) }
    }
    val missing = topic.concepts.filterNot { it in covered }

    // 2. 第 1 轮：肯定讲对的点 + 抛出核心反例追问
    if (round == 1) {
        val ack = if (covered.isNotEmpty()) {
            "老师讲「${covered.first().label}」这一下点醒我了！"
        } else {
            "谢谢老师，我记下了你的大方向，但还差一点没转过弯。"
        }
        return OfflineSocraticResponse(
            replyText = "$ack ${topic.counterexampleFollowUp}",
            tag = "反例追问 · 第 1 轮",
            shouldProduceEvaluation = false,
        )
    }

    // 3. 第 2 轮：若已经覆盖 >=3 个核心要点，直接完成并产出评估卡；否则再追问最后 1 个盲点
    if (round == 2) {
        return if (covered.size >= 3) {
            OfflineSocraticResponse(
                replyText = "哇，你连最容易踩的反例和边界都给我讲透了！我现在不仅自己会做，也能给别人复述清楚了，谢谢老师！",
                tag = "学生顿悟 · 核验通过",
                shouldProduceEvaluation = true,
            )
        } else {
            val missingHint = missing.firstOrNull()?.label
            val probe = if (missingHint != null) {
                "好像快完全明白了！老师，那关于「$missingHint」这块能再补一句吗？${topic.closingChallengeFollowUp}"
            } else {
                topic.closingChallengeFollowUp
            }
            OfflineSocraticResponse(
                replyText = probe,
                tag = "边界确认 · 第 2 轮",
                shouldProduceEvaluation = false,
            )
        }
    }

    // 4. 第 3 轮及以后：给出完整总结反馈并产出「反向教学评估卡」
    val finalText = when {
        covered.size >= 3 -> "太棒了老师，这三轮反例追问全被你稳稳接住了！我把你的逻辑链记到笔记里了。"
        covered.size == 2 -> "明白主体思路啦！不过还有 ${missing.size} 处边界细节我有点拿不准，我们对照下面的评估卡一起查漏补缺吧。"
        else -> "谢谢老师耐心带我理思路！我们先把下面标出来的关键边界补齐，回头再试讲一遍会更顺。"
    }
    return OfflineSocraticResponse(
        replyText = finalText,
        tag = "反向教学小结",
        shouldProduceEvaluation = true,
    )
}

private fun evaluateReverseTeaching(
    topic: ReverseTeachingTopic,
    teacherUtterances: List<String>,
    roundsCompleted: Int,
    modeLabel: String,
): ReverseTeachingEvaluation {
    val combined = teacherUtterances.joinToString("\n").lowercase()
    val covered = topic.concepts.filter { rule ->
        rule.keywords.any { combined.contains(it.lowercase()) }
    }.map { it.label }
    val missing = topic.concepts.map { it.label }.filterNot { it in covered }
    val unresolvedTraps = topic.misconceptions.filter { trap ->
        val triggered = trap.triggerKeywords.any { combined.contains(it.lowercase()) }
        val negated = trap.safeNegationKeywords.any { combined.contains(it.lowercase()) }
        triggered && !negated
    }.map { it.label }

    val totalLength = teacherUtterances.sumOf { it.trim().length }
    val verdict = when {
        covered.size >= 3 && unresolvedTraps.isEmpty() -> MasteryStatus.CAN_TEACH
        covered.size >= 2 && unresolvedTraps.isEmpty() -> MasteryStatus.INDEPENDENT
        covered.size >= 1 || totalLength >= 36 -> MasteryStatus.GUIDED
        else -> MasteryStatus.SEEN
    }

    val summary = when (verdict) {
        MasteryStatus.CAN_TEACH ->
            "经受住 $roundsCompleted 轮反例追问，准确说清「${topic.title}」的底层逻辑与适用边界，符合最高档「Lv.5 能讲明白」证据标准。"
        MasteryStatus.INDEPENDENT ->
            "核心思路清晰并回应了关键反例，补齐剩余 ${missing.size} 项边界表述后即可晋级「Lv.5 能讲明白」。"
        MasteryStatus.GUIDED ->
            "已抓住部分直觉，但在反例与严格前提上仍有模糊区，建议回看讲义边界后再试讲一遍。"
        else ->
            "当前讲解较简略，暂不足以证明独立掌握，系统拒绝虚高评级并已标记待补充表达证据。"
    }

    return ReverseTeachingEvaluation(
        topicId = topic.id,
        topicTitle = topic.title,
        subjectLabel = topic.subjectLabel,
        verdict = verdict,
        coveredConcepts = covered,
        missingConcepts = missing,
        detectedMisconceptions = unresolvedTraps,
        roundsCompleted = roundsCompleted,
        summary = summary,
        modeLabel = modeLabel,
    )
}
