package team.mino.feature.onboarding.fake

import kotlinx.coroutines.CompletableDeferred
import team.mino.core.domain.model.OnboardingProgress
import team.mino.core.domain.model.OnboardingStep
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.repository.OnboardingProgressRepository
import team.mino.core.domain.repository.SessionRepository

/**
 * 실제 구현처럼 값을 간직하는 [OnboardingProgressRepository] 테스트 더블.
 *
 * 쓰기는 자기 값과 지금 세션의 ID만 바꾸고 나머지는 그대로 둔다. 세션이 없으면 아무것도 적지 않는다.
 * 모두 지우는 것은 [reset]뿐이다. 그래서 앞 계정의 방 ID가 새 세션 ID와 묶이는 사고도 그대로 재현된다.
 */
internal class FakeOnboardingProgressRepository(
    private val sessionRepository: SessionRepository,
    private val callLog: CallLog,
) : OnboardingProgressRepository {
    var progress: OnboardingProgress = OnboardingProgress()

    /** 값이 있으면 [getProgress]가 이것이 완료될 때까지 멈춘다. */
    var readGate: CompletableDeferred<Unit>? = null

    /**
     * 값이 있으면 모든 쓰기가 이것이 완료될 때까지 멈춘다. 호출은 멈추기 전에, 값은 풀린 뒤에 남는다.
     * 쓰기가 시작됐지만 끝나지 않은 순간을 붙잡아 화면이 먼저 움직이지 않는지 본다.
     */
    var writeGate: CompletableDeferred<Unit>? = null

    /** 여기에 적힌 쓰기는 그 예외를 던진다. 호출은 남고 값은 바뀌지 않는다. */
    val writeFailures = mutableMapOf<Call, Throwable>()

    override suspend fun getProgress(): OnboardingProgress {
        readGate?.await()
        return progress
    }

    override suspend fun setCurrentStep(step: OnboardingStep) =
        write(Call.SetCurrentStep(step)) { copy(lastStep = step) }

    override suspend fun setCreatedRoomId(roomId: String) =
        write(Call.SetCreatedRoomId(roomId)) { copy(createdRoomId = roomId) }

    override suspend fun setInvitedRoomId(roomId: String) =
        write(Call.SetInvitedRoomId(roomId)) { copy(invitedRoomId = roomId) }

    override suspend fun markCompleted() = write(Call.MarkCompleted) { copy(isCompleted = true) }

    override suspend fun reset() {
        callLog.record(Call.Reset)
        writeGate?.await()
        progress = OnboardingProgress()
    }

    private suspend fun write(
        call: Call,
        change: OnboardingProgress.() -> OnboardingProgress,
    ) {
        callLog.record(call)
        writeGate?.await()
        writeFailures[call]?.let { throw it }
        val session = sessionRepository.currentState() as? SessionState.Active ?: return
        progress = progress.change().copy(sessionId = session.id)
    }
}
