package cn.mindnook.mobile

import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.ConnectionMode
import cn.mindnook.mobile.data.memory.InMemoryMemoryStore
import cn.mindnook.mobile.data.memory.LocalMemoryEngine
import cn.mindnook.mobile.data.memory.MemoryContextBundle
import cn.mindnook.mobile.data.memory.MemoryEntry
import cn.mindnook.mobile.data.memory.MemoryExtractor
import cn.mindnook.mobile.data.memory.MemoryGuardrailException
import cn.mindnook.mobile.data.memory.MemoryKind
import cn.mindnook.mobile.data.memory.MemoryPromptAssembler
import cn.mindnook.mobile.data.memory.MemoryScope
import cn.mindnook.mobile.data.memory.MemorySecurityGuard
import cn.mindnook.mobile.data.memory.MemorySource
import cn.mindnook.mobile.data.memory.MemoryTier
import cn.mindnook.mobile.data.memory.MemoryTokenizer
import cn.mindnook.mobile.data.memory.ResolveWeakPointResult
import cn.mindnook.mobile.data.memory.SensitiveMemoryException
import cn.mindnook.mobile.data.network.DirectLlmClient
import cn.mindnook.mobile.data.network.DirectLlmConfig
import cn.mindnook.mobile.data.repository.MindNookRepositoryImpl
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LocalMemoryEngineTest {

    private var nowMs: Long = 1_750_000_000_000L
    private lateinit var store: InMemoryMemoryStore
    private lateinit var engine: LocalMemoryEngine
    private lateinit var assembler: MemoryPromptAssembler

    @Before
    fun setUp() {
        AppConfig.resetForTests()
        nowMs = 1_750_000_000_000L
        store = InMemoryMemoryStore()
        engine = LocalMemoryEngine(store = store, clock = { nowMs })
        assembler = MemoryPromptAssembler(store = store, clock = { nowMs })
    }

    @After
    fun tearDown() {
        AppConfig.resetForTests()
    }

    @Test
    fun `isolates MOCK, DIRECT_LLM and BACKEND namespaces completely`() {
        engine.upsert(
            MemoryEntry(
                profileMode = ConnectionMode.MOCK,
                scope = MemoryScope.SUBJECT,
                subjectId = "math",
                slotKey = "weak_point:lhopital",
                tier = MemoryTier.SUBJECT,
                kind = MemoryKind.WEAK_POINT,
                content = "MOCK 命名空间：洛必达法则未检查 0/0 条件",
                source = MemorySource.DAILY_RETEST,
            ),
        )
        engine.upsert(
            MemoryEntry(
                profileMode = ConnectionMode.DIRECT_LLM,
                scope = MemoryScope.SUBJECT,
                subjectId = "math",
                slotKey = "weak_point:lhopital",
                tier = MemoryTier.SUBJECT,
                kind = MemoryKind.WEAK_POINT,
                content = "DIRECT 命名空间：洛必达法则分母求导遗漏链式法则",
                source = MemorySource.SELF_QUIZ,
            ),
        )
        engine.upsert(
            MemoryEntry(
                profileMode = ConnectionMode.BACKEND,
                scope = MemoryScope.SUBJECT,
                subjectId = "math",
                slotKey = "weak_point:lhopital",
                tier = MemoryTier.SUBJECT,
                kind = MemoryKind.WEAK_POINT,
                content = "BACKEND 命名空间：洛必达极限不存在时误判",
                source = MemorySource.REVERSE_TEACHING,
            ),
        )

        val mockHits = engine.search(ConnectionMode.MOCK, "洛必达")
        val directHits = engine.search(ConnectionMode.DIRECT_LLM, "洛必达")
        val backendHits = engine.search(ConnectionMode.BACKEND, "洛必达")

        assertEquals(1, mockHits.size)
        assertTrue(mockHits.single().content.startsWith("MOCK 命名空间"))
        assertEquals(1, directHits.size)
        assertTrue(directHits.single().content.startsWith("DIRECT 命名空间"))
        assertEquals(1, backendHits.size)
        assertTrue(backendHits.single().content.startsWith("BACKEND 命名空间"))

        // 清空 MOCK 绝不影响 DIRECT_LLM 与 BACKEND
        engine.clearProfile(ConnectionMode.MOCK)
        assertTrue(engine.list(ConnectionMode.MOCK).isEmpty())
        assertEquals(1, engine.list(ConnectionMode.DIRECT_LLM).size)
        assertEquals(1, engine.list(ConnectionMode.BACKEND).size)
    }

    @Test
    fun `prevents cross-subject collision for identical slotKey`() {
        val mathWrite = engine.upsert(
            MemoryEntry(
                profileMode = ConnectionMode.DIRECT_LLM,
                scope = MemoryScope.SUBJECT,
                subjectId = "math",
                slotKey = "boundary_condition",
                tier = MemoryTier.SUBJECT,
                kind = MemoryKind.MISCONCEPTION,
                content = "数学：闭区间连续与开区间可导边界条件易漏",
                source = MemorySource.CHAT,
            ),
        )
        val cppWrite = engine.upsert(
            MemoryEntry(
                profileMode = ConnectionMode.DIRECT_LLM,
                scope = MemoryScope.SUBJECT,
                subjectId = "cpp",
                slotKey = "boundary_condition",
                tier = MemoryTier.SUBJECT,
                kind = MemoryKind.MISCONCEPTION,
                content = "计算机：二分查找 left <= right 与数组下标越界边界条件",
                source = MemorySource.CHAT,
            ),
        )

        assertFalse(mathWrite.entry.id == cppWrite.entry.id)
        assertEquals(1, engine.list(ConnectionMode.DIRECT_LLM, subjectId = "math").size)
        assertEquals(1, engine.list(ConnectionMode.DIRECT_LLM, subjectId = "cpp").size)

        // 覆盖数学的 boundary_condition 绝不覆盖计算机的同名 slotKey
        nowMs += 1_000L
        engine.upsert(
            MemoryEntry(
                profileMode = ConnectionMode.DIRECT_LLM,
                scope = MemoryScope.SUBJECT,
                subjectId = "math",
                slotKey = "boundary_condition",
                tier = MemoryTier.SUBJECT,
                kind = MemoryKind.MISCONCEPTION,
                content = "数学更新：极值点必须额外校验端点边界条件",
                source = MemorySource.CHAT,
            ),
        )

        val mathAfter = engine.list(ConnectionMode.DIRECT_LLM, subjectId = "math")
        val cppAfter = engine.list(ConnectionMode.DIRECT_LLM, subjectId = "cpp")
        assertEquals(1, mathAfter.size)
        assertEquals("数学更新：极值点必须额外校验端点边界条件", mathAfter.single().content)
        assertEquals(1, cppAfter.size)
        assertEquals("计算机：二分查找 left <= right 与数组下标越界边界条件", cppAfter.single().content)
    }

    @Test
    fun `overwrites preference on same slotKey and restores previous snapshot via undo token`() {
        val first = engine.upsert(
            MemoryEntry(
                profileMode = ConnectionMode.DIRECT_LLM,
                scope = MemoryScope.GLOBAL,
                subjectId = null,
                slotKey = "teaching_style_order",
                tier = MemoryTier.CORE,
                kind = MemoryKind.PREFERENCE,
                content = "讲解顺序偏好：先给严格定义再举例",
                source = MemorySource.USER_MANUAL,
            ),
        )
        assertNotNull(first.undoToken)

        nowMs += 2_000L
        val second = engine.upsert(
            MemoryEntry(
                profileMode = ConnectionMode.DIRECT_LLM,
                scope = MemoryScope.GLOBAL,
                subjectId = null,
                slotKey = "teaching_style_order",
                tier = MemoryTier.CORE,
                kind = MemoryKind.PREFERENCE,
                content = "讲解顺序偏好：先举具体例子再推导公式",
                source = MemorySource.CHAT,
            ),
        )
        assertEquals(first.entry.id, second.entry.id)
        assertEquals(2, second.entry.evidenceCount)
        assertEquals("讲解顺序偏好：先举具体例子再推导公式", engine.list(ConnectionMode.DIRECT_LLM).single().content)

        // 一键撤销覆盖，恢复旧快照
        val undoOverwrite = requireNotNull(second.undoToken)
        assertTrue(engine.restore(undoOverwrite))
        val restored = engine.list(ConnectionMode.DIRECT_LLM).single()
        assertEquals("讲解顺序偏好：先给严格定义再举例", restored.content)
        assertEquals(1, restored.evidenceCount)

        // 再撤销最初的新增，条目进入软删除且不再可见
        assertTrue(engine.restore(requireNotNull(first.undoToken)))
        assertTrue(engine.list(ConnectionMode.DIRECT_LLM).isEmpty())
    }

    @Test
    fun `soft delete and archive immediately evict from active FTS index and support restore`() {
        val created = engine.upsert(
            MemoryEntry(
                profileMode = ConnectionMode.MOCK,
                scope = MemoryScope.SUBJECT,
                subjectId = "math",
                slotKey = "misconception:taylor",
                tier = MemoryTier.SUBJECT,
                kind = MemoryKind.MISCONCEPTION,
                content = "泰勒展开容易漏掉佩亚诺余项阶数",
                source = MemorySource.CHAT,
            ),
        ).entry

        assertTrue(store.isIndexedInActiveFts(ConnectionMode.MOCK, created.id))
        assertEquals(1, engine.search(ConnectionMode.MOCK, "泰勒展开").size)

        // 软删除立即从 FTS 活跃索引移出，绝不“删了又复活”
        val deleteToken = requireNotNull(engine.delete(created.id, ConnectionMode.MOCK))
        assertFalse(store.isIndexedInActiveFts(ConnectionMode.MOCK, created.id))
        assertTrue(engine.search(ConnectionMode.MOCK, "泰勒展开").isEmpty())
        assertTrue(engine.search(ConnectionMode.MOCK, "泰勒展开", includeArchived = true).isEmpty())

        // 撤销删除后立即重建 FTS 活跃索引
        assertTrue(engine.restore(deleteToken))
        assertTrue(store.isIndexedInActiveFts(ConnectionMode.MOCK, created.id))
        assertEquals(1, engine.search(ConnectionMode.MOCK, "泰勒展开").size)

        // 归档也立即从活跃 FTS 移除，但 includeArchived=true 可查
        val archiveToken = requireNotNull(engine.archive(created.id, archived = true, profileMode = ConnectionMode.MOCK))
        assertFalse(store.isIndexedInActiveFts(ConnectionMode.MOCK, created.id))
        assertTrue(engine.search(ConnectionMode.MOCK, "泰勒展开", includeArchived = false).isEmpty())
        assertEquals(1, engine.search(ConnectionMode.MOCK, "泰勒展开", includeArchived = true).size)
        assertTrue(engine.restore(archiveToken))
        assertTrue(store.isIndexedInActiveFts(ConnectionMode.MOCK, created.id))
    }

    @Test
    fun `enforces soft-hard boundary against self-report chat and hint-dependent resolution`() {
        // 先写入一个正式薄弱点
        engine.recordDailyRetestOutcome(
            profileMode = ConnectionMode.DIRECT_LLM,
            subjectId = "math",
            topicKey = "integration_parts",
            topicTitle = "分部积分法",
            passed = false,
            errorNote = "反对幂指三选 u 选反",
            dedupeKey = "retest_001",
        )

        // 1. 普通聊天 / 异步提炼 / 手动源 严禁直接写入 MASTERED_FACT
        var chatMasteredBlocked = false
        try {
            engine.upsert(
                MemoryEntry(
                    profileMode = ConnectionMode.DIRECT_LLM,
                    scope = MemoryScope.KNOWLEDGE_POINT,
                    subjectId = "math",
                    slotKey = "mastered:integration_parts",
                    tier = MemoryTier.SUBJECT,
                    kind = MemoryKind.MASTERED_FACT,
                    content = "学生自述：我已经完全会分部积分了",
                    source = MemorySource.CHAT,
                ),
            )
        } catch (_: MemoryGuardrailException) {
            chatMasteredBlocked = true
        }
        assertTrue("CHAT source must not forge MASTERED_FACT", chatMasteredBlocked)

        var llmMasteredBlocked = false
        try {
            engine.upsert(
                MemoryEntry(
                    profileMode = ConnectionMode.DIRECT_LLM,
                    scope = MemoryScope.KNOWLEDGE_POINT,
                    subjectId = "math",
                    slotKey = "mastered:integration_parts",
                    tier = MemoryTier.SUBJECT,
                    kind = MemoryKind.MASTERED_FACT,
                    content = "模型猜测学生已经掌握",
                    source = MemorySource.LLM_EXTRACTED,
                ),
            )
        } catch (_: MemoryGuardrailException) {
            llmMasteredBlocked = true
        }
        assertTrue("LLM_EXTRACTED source must not forge MASTERED_FACT", llmMasteredBlocked)

        // 2. 普通聊天/异步提炼试图 resolveWeakPoint 必须被拒绝，薄弱点保持活跃
        val chatResolve = engine.resolveWeakPoint(
            profileMode = ConnectionMode.DIRECT_LLM,
            subjectId = "math",
            topicKey = "integration_parts",
            source = MemorySource.CHAT,
            independent = true,
        )
        assertTrue(chatResolve is ResolveWeakPointResult.Rejected)

        val llmResolve = engine.resolveWeakPoint(
            profileMode = ConnectionMode.DIRECT_LLM,
            subjectId = "math",
            topicKey = "integration_parts",
            source = MemorySource.LLM_EXTRACTED,
            independent = true,
        )
        assertTrue(llmResolve is ResolveWeakPointResult.Rejected)

        // 3. 正式复测但依赖提示（independent = false）同样不能消除薄弱点
        val hintResolve = engine.resolveWeakPoint(
            profileMode = ConnectionMode.DIRECT_LLM,
            subjectId = "math",
            topicKey = "integration_parts",
            source = MemorySource.DAILY_RETEST,
            independent = false,
        )
        assertTrue(hintResolve is ResolveWeakPointResult.Rejected)

        val activeWeakBefore = engine.list(ConnectionMode.DIRECT_LLM, subjectId = "math", kind = MemoryKind.WEAK_POINT)
        assertEquals(1, activeWeakBefore.size)
        assertTrue(engine.list(ConnectionMode.DIRECT_LLM, subjectId = "math", kind = MemoryKind.MASTERED_FACT).isEmpty())

        // 4. 正式评测且无提示独立通过 -> 成功归档薄弱点并写入 MASTERED_FACT，且可一键撤销
        val formalResolve = engine.resolveWeakPoint(
            profileMode = ConnectionMode.DIRECT_LLM,
            subjectId = "math",
            topicKey = "integration_parts",
            source = MemorySource.DAILY_RETEST,
            independent = true,
            dedupeKey = "retest_pass_001",
        )
        assertTrue(formalResolve is ResolveWeakPointResult.Resolved)
        val resolved = formalResolve as ResolveWeakPointResult.Resolved
        assertNotNull(resolved.archivedWeakPoint)
        assertTrue(resolved.archivedWeakPoint!!.archived)
        assertEquals(MemoryKind.MASTERED_FACT, resolved.masteredFact.kind)
        assertTrue(engine.list(ConnectionMode.DIRECT_LLM, subjectId = "math", kind = MemoryKind.WEAK_POINT).isEmpty())
        assertEquals(1, engine.list(ConnectionMode.DIRECT_LLM, subjectId = "math", kind = MemoryKind.MASTERED_FACT).size)

        // 撤销 resolve：薄弱点恢复活跃，已掌握条目撤销
        assertTrue(engine.restore(requireNotNull(resolved.undoToken)))
        assertEquals(1, engine.list(ConnectionMode.DIRECT_LLM, subjectId = "math", kind = MemoryKind.WEAK_POINT).size)
        assertTrue(engine.list(ConnectionMode.DIRECT_LLM, subjectId = "math", kind = MemoryKind.MASTERED_FACT).isEmpty())
    }

    @Test
    fun `deterministic 0-LLM outcome APIs enforce idempotent dedupeKey and formal evidence rules`() {
        // 反向教学未通过 + 误区，重复提交相同 dedupeKey 不重复叠加计数
        val firstRev = engine.recordReverseTeachingOutcome(
            profileMode = ConnectionMode.MOCK,
            subjectId = "cpp",
            topicKey = "binary_search",
            topicTitle = "二分查找循环不变量",
            passedIndependently = false,
            missingConcepts = listOf("终止条件", "防溢出中点"),
            detectedMisconceptions = listOf("将闭区间写成 left < right 漏查单元素"),
            dedupeKey = "rev_evt_1",
        )
        assertEquals(2, firstRev.size)
        assertEquals(1, firstRev.first().entry.evidenceCount)

        val duplicateRev = engine.recordReverseTeachingOutcome(
            profileMode = ConnectionMode.MOCK,
            subjectId = "cpp",
            topicKey = "binary_search",
            topicTitle = "二分查找循环不变量",
            passedIndependently = false,
            missingConcepts = listOf("终止条件"),
            dedupeKey = "rev_evt_1",
        )
        assertTrue(duplicateRev.first().deduplicated)
        assertEquals(1, duplicateRev.first().entry.evidenceCount)

        // 随堂自测看提示答对 -> 仍为 WEAK_POINT，不消薄弱点
        val hintQuiz = engine.recordQuizOutcome(
            profileMode = ConnectionMode.MOCK,
            subjectId = "cpp",
            topicKey = "binary_search",
            topicTitle = "二分查找循环不变量",
            correct = true,
            usedHint = true,
            dedupeKey = "quiz_evt_1",
        )
        assertEquals(MemoryKind.WEAK_POINT, hintQuiz.single().entry.kind)
        assertEquals(2, hintQuiz.single().entry.evidenceCount)

        // 随堂自测无提示无看答案独立答对 -> 消除薄弱点并写入 MASTERED_FACT
        val passQuiz = engine.recordQuizOutcome(
            profileMode = ConnectionMode.MOCK,
            subjectId = "cpp",
            topicKey = "binary_search",
            topicTitle = "二分查找循环不变量",
            correct = true,
            usedHint = false,
            usedAnswer = false,
            dedupeKey = "quiz_evt_2",
        )
        assertEquals(MemoryKind.MASTERED_FACT, passQuiz.single().entry.kind)
        assertTrue(engine.list(ConnectionMode.MOCK, subjectId = "cpp", kind = MemoryKind.WEAK_POINT).isEmpty())
    }

    @Test
    fun `recalls Chinese memories via 2-gram with recency decay, misconception priority and exam mode isolation`() {
        // 1. 校验 2-gram 分词与 FTS5 特殊字符转义安全性
        val grams = MemoryTokenizer.tokenize("洛必达法则(0/0)")
        assertTrue(grams.contains("洛必"))
        assertTrue(grams.contains("必达"))
        assertTrue(grams.contains("法则"))
        assertTrue(grams.contains("0"))
        val safeFts = MemoryTokenizer.buildFts5MatchQuery("洛必达 \"OR\" NOT (a:b)*")
        assertNotNull(safeFts)
        assertTrue(safeFts!!.contains("\"洛必\""))

        // 2. 写入常驻 CORE 偏好 + 同主题旧已掌握 vs 新误区
        val corePref = engine.upsert(
            MemoryEntry(
                profileMode = ConnectionMode.DIRECT_LLM,
                scope = MemoryScope.GLOBAL,
                slotKey = "teaching_style_order",
                tier = MemoryTier.CORE,
                kind = MemoryKind.PREFERENCE,
                content = "先看例题再推导公式",
                source = MemorySource.USER_MANUAL,
                pinned = true,
            ),
        ).entry

        // 60 天前的已掌握事实
        val oldTime = nowMs - 60L * 86_400_000L
        nowMs = oldTime
        val oldMastered = engine.upsert(
            MemoryEntry(
                profileMode = ConnectionMode.DIRECT_LLM,
                scope = MemoryScope.KNOWLEDGE_POINT,
                subjectId = "math",
                slotKey = "mastered:lhopital_basic",
                tier = MemoryTier.SUBJECT,
                kind = MemoryKind.MASTERED_FACT,
                content = "洛必达法则基本求导步骤已经掌握",
                source = MemorySource.SELF_QUIZ,
                createdAt = oldTime,
                updatedAt = oldTime,
            ),
        ).entry

        // 今天的误区（应显著高于 60 天前的已掌握事实）
        nowMs = oldTime + 60L * 86_400_000L
        val freshMisconception = engine.upsert(
            MemoryEntry(
                profileMode = ConnectionMode.DIRECT_LLM,
                scope = MemoryScope.KNOWLEDGE_POINT,
                subjectId = "math",
                slotKey = "misconception:lhopital_prereq",
                tier = MemoryTier.SUBJECT,
                kind = MemoryKind.MISCONCEPTION,
                content = "洛必达法则容易忘记先检查 0/0 或无穷比无穷前提",
                source = MemorySource.CHAT,
            ),
        ).entry

        val bundle = assembler.buildContext(
            profileMode = ConnectionMode.DIRECT_LLM,
            subjectId = "math",
            userQuery = "请问洛必达法则什么时候能用？",
            isExamMode = false,
            maxChars = 1000,
        )
        assertFalse(bundle.isEmpty)
        assertTrue(bundle.promptBlock.startsWith("<learner_memory>"))
        assertTrue(bundle.promptBlock.endsWith("</learner_memory>"))
        assertTrue(bundle.promptBlock.length <= 1000)
        assertTrue(bundle.coreItems.any { it.id == corePref.id })
        assertTrue(bundle.recalledItems.size >= 2)
        assertEquals(
            "Recent misconception must outrank older mastered fact",
            freshMisconception.id,
            bundle.recalledItems.first().id,
        )
        assertTrue(bundle.usedMemoryIds.containsAll(listOf(corePref.id, freshMisconception.id, oldMastered.id)))

        // 3. 考试模式严格隔离：必须返回完全空的 bundle
        val examBundle = assembler.buildContext(
            profileMode = ConnectionMode.DIRECT_LLM,
            subjectId = "math",
            userQuery = "请问洛必达法则什么时候能用？",
            isExamMode = true,
            maxChars = 1000,
        )
        assertEquals(MemoryContextBundle.EMPTY, examBundle)
        assertTrue(examBundle.promptBlock.isEmpty())
        assertTrue(examBundle.usedMemoryIds.isEmpty())
    }

    @Test
    fun `rejects sensitive API keys and Bearer tokens before persistence`() {
        val secrets = listOf(
            "我的密钥是 sk-proj-abc123456789xyz 请记住",
            "Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.sig",
            "请保存 api_key=mySuperSecretToken98765",
            "api_key: \"secret_99887766\"",
        )
        for (secretText in secrets) {
            assertTrue("Expected secret detection for: $secretText", MemorySecurityGuard.containsSecret(secretText))
            var rejected = false
            try {
                engine.upsert(
                    MemoryEntry(
                        profileMode = ConnectionMode.DIRECT_LLM,
                        scope = MemoryScope.GLOBAL,
                        tier = MemoryTier.CORE,
                        kind = MemoryKind.PREFERENCE,
                        content = secretText,
                        source = MemorySource.CHAT,
                    ),
                )
            } catch (e: SensitiveMemoryException) {
                rejected = true
                // 异常信息本身也不能泄露原文密钥
                assertFalse(e.message.orEmpty().contains("sk-proj-"))
                assertFalse(e.message.orEmpty().contains("mySuperSecretToken"))
            }
            assertTrue("Sensitive content must be rejected: $secretText", rejected)
        }

        // 运行时配置的直连 Key 也必须被拦截
        AppConfig.updateConfig(directApiKey = "custom-provider-token-998877")
        var runtimeKeyRejected = false
        try {
            store.saveEntry(
                MemoryEntry(
                    profileMode = ConnectionMode.DIRECT_LLM,
                    scope = MemoryScope.GLOBAL,
                    tier = MemoryTier.CORE,
                    kind = MemoryKind.PREFERENCE,
                    content = "记住 custom-provider-token-998877",
                    source = MemorySource.USER_MANUAL,
                ),
            )
        } catch (_: SensitiveMemoryException) {
            runtimeKeyRejected = true
        }
        assertTrue(runtimeKeyRejected)
        assertTrue(engine.list(ConnectionMode.DIRECT_LLM).isEmpty())
    }

    @Test
    fun `extractor gates trivial chat, runs deterministic MOCK rules, and tolerates malformed DIRECT_LLM JSON`() = runTest {
        val server = MockWebServer()
        server.start()
        try {
            val client = DirectLlmClient(baseClient = OkHttpClient())
            val extractor = MemoryExtractor(engine = engine, directLlmClient = client)

            // 1. 门控函数：跳过寒暄、极短句、纯确认词与含密钥消息
            assertFalse(extractor.shouldExtract("你好", "你好，请问要学什么？"))
            assertFalse(extractor.shouldExtract("好的！", "我们继续"))
            assertFalse(extractor.shouldExtract("谢谢", "不客气"))
            assertFalse(extractor.shouldExtract("ok", "sure"))
            assertFalse(extractor.shouldExtract("嗯嗯", "好的"))
            assertFalse(extractor.shouldExtract("我的 key 是 sk-abc1234567890xyz", "请勿泄露"))

            assertTrue(extractor.shouldExtract("以后先举例再推导", "好的"))
            assertTrue(extractor.shouldExtract("先给定义", "明白"))
            assertTrue(extractor.shouldExtract("我总是搞混拉格朗日中值定理和柯西中值定理", "我们来对比一下"))

            // 2. MOCK 模式下 0-LLM 确定性抽取 + 偏好冲突覆盖
            val mock1 = extractor.extractAndSave(
                profileMode = ConnectionMode.MOCK,
                subjectId = "math",
                userMessage = "以后请先举例再推导，我总是搞混导数存在和连续的关系",
                assistantReply = "好的，后续会先看例题。",
            )
            assertEquals(2, mock1.size)
            assertTrue(mock1.any { it.entry.kind == MemoryKind.PREFERENCE && it.entry.slotKey == MemoryExtractor.SLOT_TEACHING_ORDER })
            assertTrue(mock1.any { it.entry.kind == MemoryKind.MISCONCEPTION })

            nowMs += 1_000L
            val mock2 = extractor.extractAndSave(
                profileMode = ConnectionMode.MOCK,
                subjectId = "math",
                userMessage = "还是先给定义再讲例题吧",
                assistantReply = "已切换为先定义后例题。",
            )
            assertEquals(1, mock2.size)
            val mockPrefs = engine.list(ConnectionMode.MOCK, kind = MemoryKind.PREFERENCE)
            assertEquals(1, mockPrefs.size)
            assertTrue(mockPrefs.single().content.contains("先给严格定义"))

            // 3. DIRECT_LLM 下：剥离围栏、过滤非法 mastered_fact 与敏感凭据、保留合法项
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .addHeader("Content-Type", "application/json")
                    .setBody(
                        """
                        {
                          "id": "chatcmpl-ext-1",
                          "choices": [{
                            "index": 0,
                            "message": {
                              "role": "assistant",
                              "content": "```json\n[{\"kind\":\"preference\",\"scope\":\"global\",\"slot_key\":\"teaching_style_order\",\"content\":\"偏好先画图再推导公式\"},{\"kind\":\"mastered_fact\",\"scope\":\"subject\",\"slot_key\":\"fake\",\"content\":\"已经完全掌握微积分\"},{\"kind\":\"misconception\",\"scope\":\"subject\",\"slot_key\":\"secret_leak\",\"content\":\"我的 api_key=sk-1234567890abcdef\"},{\"kind\":\"goal\",\"scope\":\"subject\",\"slot_key\":\"exam_goal\",\"content\":\"本学期高数期末冲刺 90 分\"}]\n```"
                            }
                          }]
                        }
                        """.trimIndent(),
                    ),
            )
            val directConfig = DirectLlmConfig(
                baseUrl = server.url("/v1").toString(),
                apiKey = "sk-test-extractor-key-1234",
                model = "deepseek-chat",
            )
            val directSaved = extractor.extractAndSave(
                profileMode = ConnectionMode.DIRECT_LLM,
                subjectId = "math",
                userMessage = "我期末高数想冲刺 90 分，以后最好先画图再推导",
                assistantReply = "收到，我们按这个节奏推进。",
                directConfig = directConfig,
            )
            assertEquals(2, directSaved.size)
            assertTrue(directSaved.none { it.entry.kind == MemoryKind.MASTERED_FACT })
            assertTrue(directSaved.any { it.entry.kind == MemoryKind.PREFERENCE })
            assertTrue(directSaved.any { it.entry.kind == MemoryKind.GOAL })

            // 4. DIRECT_LLM 畸形 JSON 或 HTTP 500 静默降级返回空列表，绝不抛异常
            server.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .addHeader("Content-Type", "application/json")
                    .setBody("""{"choices":[{"message":{"role":"assistant","content":"这不是合法的 JSON 数组 {broken"}}]}"""),
            )
            val badJsonResult = extractor.extractAndSave(
                profileMode = ConnectionMode.DIRECT_LLM,
                subjectId = "math",
                userMessage = "以后请一步一步讲清楚细节",
                assistantReply = "好的。",
                directConfig = directConfig,
            )
            assertTrue(badJsonResult.isEmpty())

            server.enqueue(MockResponse().setResponseCode(500).setBody("""{"error":{"message":"server down"}}"""))
            val httpErrResult = extractor.extractAndSave(
                profileMode = ConnectionMode.DIRECT_LLM,
                subjectId = "math",
                userMessage = "以后请一步一步讲清楚细节",
                assistantReply = "好的。",
                directConfig = directConfig,
            )
            assertTrue(httpErrResult.isEmpty())
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `repository facade exposes local memory operations cleanly`() {
        val repo = MindNookRepositoryImpl(useMockData = true)
        val upsert = repo.upsertLocalMemory(
            MemoryEntry(
                profileMode = ConnectionMode.MOCK,
                scope = MemoryScope.GLOBAL,
                slotKey = "teaching_style_order",
                tier = MemoryTier.CORE,
                kind = MemoryKind.PREFERENCE,
                content = "先看直观例题再总结通法",
                source = MemorySource.USER_MANUAL,
            ),
        )
        val pinned = repo.toggleLocalMemoryPin(upsert.entry.id, ConnectionMode.MOCK)
        assertNotNull(pinned)
        assertTrue(pinned!!.pinned)

        val ctx = repo.buildLocalMemoryContext(
            subjectId = "math",
            userQuery = "如何理解中值定理",
            isExamMode = false,
            profileMode = ConnectionMode.MOCK,
        )
        assertTrue(ctx.promptBlock.contains("<learner_memory>"))
        assertTrue(ctx.usedMemoryIds.contains(upsert.entry.id))

        val deletedToken = requireNotNull(repo.deleteLocalMemory(upsert.entry.id, ConnectionMode.MOCK))
        assertTrue(repo.searchLocalMemories("直观例题", profileMode = ConnectionMode.MOCK).isEmpty())
        assertTrue(repo.restoreLocalMemory(deletedToken))
        assertEquals(1, repo.searchLocalMemories("直观例题", profileMode = ConnectionMode.MOCK).size)
        assertNull(repo.deleteLocalMemory(upsert.entry.id, ConnectionMode.DIRECT_LLM))
    }
}
