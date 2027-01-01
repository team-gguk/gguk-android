package team.mino.core.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Test
import team.mino.core.domain.model.OnboardingProgress
import team.mino.core.domain.model.OnboardingStep
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType

/** 판정표는 `docs/specs/onboarding-flow/contracts/onboarding-progress.md` §2가 소유한다. */
class ResolveOnboardingStepUseCaseTest {
    private val resolveOnboardingStep = ResolveOnboardingStepUseCase()

    @Test
    fun `FR-001 FR-004 FR-023 TS-037 TS-043 TS-044 EC-023 EC-034 회원은 표의 단계를 연다`() {
        val expectations =
            listOf(
                // EC-034
                Case(OnboardingStep.PROFILE, createdRoomId = null) to OnboardingStep.ROOM_FORM,
                Case(OnboardingStep.PROFILE, createdRoomId = ROOM_ID) to OnboardingStep.ROOM_FORM,
                // TS-037
                Case(OnboardingStep.ROOM_FORM, createdRoomId = null) to OnboardingStep.ROOM_FORM,
                // EC-023
                Case(OnboardingStep.ROOM_FORM, createdRoomId = ROOM_ID) to OnboardingStep.INVITE,
                // TS-043
                Case(OnboardingStep.INVITE, createdRoomId = ROOM_ID) to OnboardingStep.INVITE,
                // FR-004
                Case(OnboardingStep.INVITE, createdRoomId = null) to OnboardingStep.TUTORIAL,
                // TS-044
                Case(OnboardingStep.TUTORIAL, createdRoomId = null) to OnboardingStep.TUTORIAL,
                Case(OnboardingStep.TUTORIAL, createdRoomId = ROOM_ID) to OnboardingStep.TUTORIAL,
            )

        assertEquals(expectations, resolveAll(expectations.map { it.first }, SessionType.MEMBER))
    }

    @Test
    fun `FR-001 FR-023 TS-044 EC-021 EC-034 비회원은 어디서 멈췄든 튜토리얼을 연다`() {
        val expectations =
            OnboardingStep.entries
                .flatMap { step -> listOf(Case(step, createdRoomId = null), Case(step, createdRoomId = ROOM_ID)) }
                .map { it to OnboardingStep.TUTORIAL }

        assertEquals(expectations, resolveAll(expectations.map { it.first }, SessionType.GUEST))
    }

    /** 조합과 결과를 짝지어 돌려준다. 목록째 비교하면 어긋난 조합이 실패 메시지에 드러난다. */
    private fun resolveAll(
        cases: List<Case>,
        type: SessionType,
    ): List<Pair<Case, OnboardingStep>> =
        cases.map { case ->
            case to
                resolveOnboardingStep(
                    progress = OnboardingProgress(lastStep = case.lastStep, createdRoomId = case.createdRoomId),
                    session = SessionState.Active(type = type, id = "session-1"),
                )
        }

    private data class Case(
        val lastStep: OnboardingStep,
        val createdRoomId: String?,
    )

    private companion object {
        const val ROOM_ID = "room-1"
    }
}
