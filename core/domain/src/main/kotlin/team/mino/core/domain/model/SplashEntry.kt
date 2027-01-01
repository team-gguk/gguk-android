package team.mino.core.domain.model

/**
 * 스플래시 다음에 진입할 지점. `ResolveSplashEntryUseCase`의 반환 타입이다.
 *
 * 어떤 조건에서 어느 값이 되는지는 `docs/specs/splash-screen/contracts/splash-entry-decision.md` §1이 소유한다.
 * 실패는 이 타입으로 표현하지 않는다 — 예외로 던져진다.
 */
sealed interface SplashEntry {
    /** 로그인 화면으로 간다. [hasInvite]는 초대로 온 사용자인지다. */
    data class Login(val hasInvite: Boolean) : SplashEntry

    /**
     * 온보딩으로 간다. 프로필 설정부터인지 멈춘 단계부터인지는 이 타입이 가르지 않는다 — 온보딩이 정한다
     * (`ResolveOnboardingStepUseCase`).
     *
     * [fromInviteLink]는 온보딩을 멈춘 회원이 초대 링크로 들어왔는지다.
     */
    data class Onboarding(val fromInviteLink: Boolean) : SplashEntry

    /** 메인 탭으로 간다. */
    data object Main : SplashEntry

    /** 회원이 [inviteCode]의 초대를 처리할 차례다. 참여는 아직 하지 않았다. */
    data class JoinInvitation(val inviteCode: String) : SplashEntry
}
