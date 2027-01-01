package team.mino.feature.onboarding.flow.vm

import team.mino.core.common.android.architecture.Intent

/**
 * 온보딩의 단계를 옮기는 신호. 처리하는 조건은
 * `docs/specs/onboarding-flow/contracts/onboarding-flow-ui.md` §2가 소유한다.
 *
 * 맞지 않는 때에 온 인텐트는 ViewModel이 버리므로 화면에서 버튼을 잠그지 않는다(UX-005).
 */
internal sealed interface OnboardingFlowIntent : Intent {
    /** [fromInviteLink]는 멈춘 온보딩을 초대 링크로 다시 열었는지다. 되살아난 경우는 거짓이다. */
    data class Start(
        val fromInviteLink: Boolean,
    ) : OnboardingFlowIntent

    /** 위임 화면을 실제로 열었다. */
    data class DelegateOpened(
        val screen: DelegateScreen,
    ) : OnboardingFlowIntent

    data object ProfileSaved : OnboardingFlowIntent

    /** 프로필 설정에서 프로필이 있는 계정으로 로그인했다. */
    data object ProfileSignedIn : OnboardingFlowIntent

    data object ProfileCanceled : OnboardingFlowIntent

    data class RoomCreated(
        val roomId: String,
    ) : OnboardingFlowIntent

    /** 친구 초대에서 돌아가 만든 방을 고쳤다. */
    data object RoomUpdated : OnboardingFlowIntent

    data object RoomFormSkipped : OnboardingFlowIntent

    data object RoomFormCanceled : OnboardingFlowIntent

    data object InviteClosed : OnboardingFlowIntent

    data object InviteBackClicked : OnboardingFlowIntent

    /** 튜토리얼을 건너뛰었거나 끝까지 봤다. */
    data object TutorialFinished : OnboardingFlowIntent

    data object InvitationRetryClicked : OnboardingFlowIntent

    data object InvitationLaterClicked : OnboardingFlowIntent

    data object InvitationUnavailableConfirmed : OnboardingFlowIntent
}
