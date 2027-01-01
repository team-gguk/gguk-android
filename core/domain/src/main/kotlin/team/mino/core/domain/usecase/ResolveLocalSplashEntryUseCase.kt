package team.mino.core.domain.usecase

import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.model.SplashEntry
import team.mino.core.domain.repository.OnboardingProgressRepository
import team.mino.core.domain.repository.PendingInvitationRepository
import team.mino.core.domain.repository.SessionRepository
import javax.inject.Inject

/**
 * 서버의 답 없이 메인 탭을 열어도 되는지 로컬 값만으로 정한다. 열 수 없으면 `null`이다.
 *
 * 비회원의 기억한 초대는 지우지 않는다. 결과를 실제로 쓰는 호출자가 지운다.
 *
 * 조건과 부르는 시점은 `docs/specs/splash-screen/contracts/splash-entry-decision.md` §4가 소유한다.
 */
class ResolveLocalSplashEntryUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val onboardingProgressRepository: OnboardingProgressRepository,
    private val pendingInvitationRepository: PendingInvitationRepository,
) {
    suspend operator fun invoke(isInviteLinkEntry: Boolean): SplashEntry.Main? {
        if (isInviteLinkEntry) return null
        val session = sessionRepository.currentState() as? SessionState.Active ?: return null
        val progress = onboardingProgressRepository.getProgress()
        val isCompletedInSession = progress.isCompleted && progress.sessionId == session.id
        if (!isCompletedInSession) return null

        val hasInviteToJoin =
            session.type == SessionType.MEMBER && pendingInvitationRepository.getInviteCode() != null
        return if (hasInviteToJoin) null else SplashEntry.Main
    }
}
