package team.mino.core.domain.usecase

import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SplashEntry
import team.mino.core.domain.repository.OnboardingProgressRepository
import team.mino.core.domain.repository.SessionRepository
import javax.inject.Inject

/**
 * 서버의 답 없이 메인 탭을 열어도 되는지 로컬 값만으로 정한다. 열 수 없으면 `null`이다.
 *
 * 조건과 부르는 시점은 `docs/specs/splash-screen/contracts/splash-entry-decision.md` §4가 소유한다.
 */
class ResolveLocalSplashEntryUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val onboardingProgressRepository: OnboardingProgressRepository,
) {
    suspend operator fun invoke(): SplashEntry.Main? {
        val session = sessionRepository.currentState() as? SessionState.Active ?: return null
        val progress = onboardingProgressRepository.getProgress()
        val isCompletedInSession = progress.isCompleted && progress.sessionId == session.id
        return if (isCompletedInSession) SplashEntry.Main else null
    }
}
