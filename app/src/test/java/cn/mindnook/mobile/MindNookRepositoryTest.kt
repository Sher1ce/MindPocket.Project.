package cn.mindnook.mobile

import cn.mindnook.mobile.data.AppConfig
import cn.mindnook.mobile.data.mock.MockStudentFixtures
import cn.mindnook.mobile.data.network.DataResult
import cn.mindnook.mobile.data.network.EmptyReason
import cn.mindnook.mobile.data.repository.MindNookRepositoryImpl
import cn.mindnook.mobile.model.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class MindNookRepositoryTest {

    private lateinit var repository: MindNookRepositoryImpl

    @Before
    fun setUp() {
        AppConfig.mockLatencyMs = 0L
        AppConfig.mockScenario = AppConfig.MockScenario.NORMAL
        repository = MindNookRepositoryImpl(useMockData = true)
    }

    @After
    fun tearDown() {
        AppConfig.mockScenario = AppConfig.MockScenario.NORMAL
        AppConfig.mockLatencyMs = 180L
    }

    @Test
    fun `mock scenario covers loading normal empty and network error states`() = runTest {
        AppConfig.mockScenario = AppConfig.MockScenario.LOADING
        assertTrue(repository.getHomeDashboard() is DataResult.Loading)

        AppConfig.mockScenario = AppConfig.MockScenario.EMPTY_NOT_ONBOARDED
        val notOnboarded = repository.getHomeDashboard() as DataResult.Empty
        assertEquals(EmptyReason.NOT_ONBOARDED, notOnboarded.reason)

        AppConfig.mockScenario = AppConfig.MockScenario.EMPTY_NO_MATERIALS
        val noMaterials = repository.listDocuments() as DataResult.Empty
        assertEquals(EmptyReason.NO_MATERIALS, noMaterials.reason)

        AppConfig.mockScenario = AppConfig.MockScenario.NETWORK_ERROR
        val err = repository.getHomeDashboard() as DataResult.Error
        assertTrue(err.error.retryable)

        AppConfig.mockScenario = AppConfig.MockScenario.NORMAL
        val ok = repository.getHomeDashboard() as DataResult.Success
        assertEquals("高等数学", ok.data.todayIntent.subjectName)
    }

    @Test
    fun `supports English stage folding switch and profile adjustment undo`() = runTest {
        val switched = repository.updateSubjectStage(
            MockStudentFixtures.SUBJECT_ENGLISH_ID,
            EnglishStage.KAOYAN,
        ) as DataResult.Success
        assertEquals(EnglishStage.KAOYAN, switched.data.stage)
        assertEquals("考研英语", switched.data.stageLabel)

        val adjusted = repository.createProfileAdjustment(
            ProfileAdjustmentCreatePayload(
                action = ProfileAdjustmentAction.LOCK,
                scope = "global",
                field = "difficulty_level",
                value = JsonPrimitive(4),
                reason = "期末冲刺提升难度",
            ),
        ) as DataResult.Success
        assertEquals(4, adjusted.data.resolvedDifficulty())
        val createdId = adjusted.data.adjustments.first().id

        val undone = repository.undoProfileAdjustment(createdId) as DataResult.Success
        assertTrue(undone.data.adjustments.first { it.id == createdId }.undone)
    }

    @Test
    fun `normalizes six-tier mastery status and reveals drill answer only after submit`() = runTest {
        assertEquals(MasteryStatus.GUIDED, MasteryStatus.fromRaw("能跟做"))
        assertEquals(MasteryStatus.INDEPENDENT, MasteryStatus.fromRaw("基本掌握"))

        val grade = repository.submitDrill(
            drillId = "drill-lhopital-01",
            body = DrillSubmitRequest(answer = "B", usedHint = false, usedAnswer = false),
        ) as DataResult.Success
        assertTrue(grade.data.correct)
        assertTrue(grade.data.independent)
        assertEquals("B", grade.data.correctAnswer)
        assertFalse(grade.data.explanation.isNullOrBlank())
    }
}
