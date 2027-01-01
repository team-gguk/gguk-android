package team.mino.core.domain.usecase

import kotlinx.coroutines.flow.first
import team.mino.core.domain.model.OnboardingStep
import team.mino.core.domain.repository.OnboardingProgressRepository
import team.mino.core.domain.repository.ProfileRepository
import javax.inject.Inject

/**
 * 로그인한 계정에 프로필이 있는지 서버에서 확인하고, 있으면 온보딩 완료를, 없으면 첫 단계를 기록한다
 * (`docs/specs/login/research.md` R-005, `docs/specs/onboarding-flow/research.md` R-031).
 *
 * 확인하지 못하면 프로필이 없는 것으로 다루지 않고 아무것도 기록하지 않은 채 실패를 그대로 전파한다(FR-008).
 */
class ConfirmLoginProfileUseCase @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val onboardingProgressRepository: OnboardingProgressRepository,
) {
    suspend operator fun invoke(): Boolean {
        profileRepository.refreshProfile()
        val hasProfile = profileRepository.observeProfile().first() != null
        if (hasProfile) {
            onboardingProgressRepository.markCompleted()
        } else {
            // 먼저 비우지 않으면 앞 계정의 완료 여부와 방 ID가 새 세션 ID와 묶인다.
            onboardingProgressRepository.reset()
            onboardingProgressRepository.setCurrentStep(OnboardingStep.PROFILE)
        }
        return hasProfile
    }
}
