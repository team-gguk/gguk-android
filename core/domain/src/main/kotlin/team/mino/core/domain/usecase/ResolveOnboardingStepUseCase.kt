package team.mino.core.domain.usecase

import team.mino.core.domain.model.OnboardingProgress
import team.mino.core.domain.model.OnboardingStep
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import javax.inject.Inject

/**
 * 프로필이 이미 있는 사용자가 다음에 볼 단계를 정한다. 조회하지 않는다.
 *
 * 판정표는 `docs/specs/onboarding-flow/contracts/onboarding-progress.md` §2가 소유한다.
 */
class ResolveOnboardingStepUseCase @Inject constructor() {
    operator fun invoke(
        progress: OnboardingProgress,
        session: SessionState.Active,
    ): OnboardingStep {
        if (session.type == SessionType.GUEST) return OnboardingStep.TUTORIAL

        val hasCreatedRoom = progress.createdRoomId != null
        return when (progress.lastStep) {
            OnboardingStep.PROFILE -> OnboardingStep.ROOM_FORM
            OnboardingStep.ROOM_FORM -> if (hasCreatedRoom) OnboardingStep.INVITE else OnboardingStep.ROOM_FORM
            OnboardingStep.INVITE -> if (hasCreatedRoom) OnboardingStep.INVITE else OnboardingStep.TUTORIAL
            OnboardingStep.TUTORIAL -> OnboardingStep.TUTORIAL
        }
    }
}
