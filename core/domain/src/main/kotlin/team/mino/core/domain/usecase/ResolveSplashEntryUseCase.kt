package team.mino.core.domain.usecase

import team.mino.core.domain.model.OnboardingProgress
import team.mino.core.domain.model.OnboardingStep
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.model.SplashEntry
import team.mino.core.domain.repository.OnboardingProgressRepository
import team.mino.core.domain.repository.PendingInvitationRepository
import team.mino.core.domain.repository.ProfileRegistrationRepository
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.errorhandling.MinoDomainException
import javax.inject.Inject

/**
 * 세션, 프로필 등록 여부, 온보딩 기록, 기억한 초대로 스플래시 다음 진입 지점을 정한다. 예전 세션이면 이어받은 뒤에 정한다.
 *
 * 판정표, 순서, 실패의 규칙은 `docs/specs/splash-screen/contracts/splash-entry-decision.md` §1~§3이,
 * 멈춘 온보딩과 마친 기록의 뜻은 `docs/specs/splash-screen/data-model.md` §2가 소유한다.
 *
 * 세션을 만들거나 초대에 참여하지 않으며, 몇 번을 다시 불러도 안전하다.
 */
class ResolveSplashEntryUseCase @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val profileRegistrationRepository: ProfileRegistrationRepository,
    private val onboardingProgressRepository: OnboardingProgressRepository,
    private val pendingInvitationRepository: PendingInvitationRepository,
) {
    /** @param isInviteLinkEntry 이번 실행이 초대 링크로 시작됐고 아직 로그인 화면을 거치지 않았는지. */
    suspend operator fun invoke(isInviteLinkEntry: Boolean): SplashEntry {
        val session = resolveActiveSession() ?: return loginWithoutSession()
        val isMember = session.type == SessionType.MEMBER
        if (!isMember && isInviteLinkEntry) return SplashEntry.Login(hasInvite = true)

        // 온보딩 기록에 따른 분기보다 먼저 부른다. isRegistered()는 미등록이면 프로필 캐시를 비우므로 건너뛰면 안 된다
        // (docs/adr/2026-08-29-onboarding-entry-decision-owned-by-onboarding.md §결정 3항).
        val isProfileRegistered =
            try {
                profileRegistrationRepository.isRegistered()
            } catch (e: MinoDomainException) {
                when (val current = sessionRepository.currentState()) {
                    SessionState.None -> return loginWithoutSession()
                    SessionState.LegacyPending -> throw e
                    is SessionState.Active -> {
                        // 지금 세션으로 온보딩을 마쳤다면 프로필은 이미 있다.
                        if (!onboardingProgressRepository.getProgress().isCompletedIn(current)) throw e
                        true
                    }
                }
            }

        if (!isProfileRegistered) {
            onboardingProgressRepository.reset()
            return SplashEntry.Onboarding(fromInviteLink = false)
        }
        if (onboardingProgressRepository.getProgress().isStoppedIn(session)) {
            return SplashEntry.Onboarding(fromInviteLink = isMember && isInviteLinkEntry)
        }

        val inviteCode = pendingInvitationRepository.getInviteCode()
        if (isMember && inviteCode != null) return SplashEntry.JoinInvitation(inviteCode)

        onboardingProgressRepository.markCompleted()
        // 비회원만 초대가 남은 채 여기에 온다. 판정하는 사이 다른 링크를 눌렀으면 새 초대는 남긴다.
        inviteCode?.let { pendingInvitationRepository.forget(it) }
        return SplashEntry.Main
    }

    private suspend fun loginWithoutSession(): SplashEntry.Login =
        SplashEntry.Login(hasInvite = pendingInvitationRepository.getInviteCode() != null)

    /** 이어받기까지 마친 지금 세션. 세션이 없으면 `null`이다. */
    private suspend fun resolveActiveSession(): SessionState.Active? {
        if (sessionRepository.currentState() == SessionState.LegacyPending) {
            try {
                sessionRepository.resumeLegacySession()
            } catch (e: MinoDomainException) {
                if (sessionRepository.currentState() != SessionState.None) throw e
            }
        }
        return when (val state = sessionRepository.currentState()) {
            SessionState.None -> null
            SessionState.LegacyPending -> error("이어받기가 끝났는데 예전 세션이 남아 있다")
            is SessionState.Active -> state
        }
    }

    private fun OnboardingProgress.isCompletedIn(session: SessionState.Active): Boolean =
        isCompleted && sessionId == session.id

    /** 세션 ID가 없는 [OnboardingStep.PROFILE]은 기록이 없는 것과 구별되지 않아 멈춘 것으로 보지 않는다. */
    private fun OnboardingProgress.isStoppedIn(session: SessionState.Active): Boolean =
        !isCompleted &&
            (sessionId == session.id || (sessionId == null && lastStep != OnboardingStep.PROFILE))
}
