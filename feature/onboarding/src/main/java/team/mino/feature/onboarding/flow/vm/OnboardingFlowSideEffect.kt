package team.mino.feature.onboarding.flow.vm

import team.mino.core.common.android.architecture.SideEffect

/**
 * 화면을 여는 지시. 나가는 조건은 `docs/specs/onboarding-flow/contracts/onboarding-flow-ui.md` §2가 소유한다.
 *
 * 채널의 소비자는 하나뿐이라 셸 한 곳에서만 수집한다. 나누면 한쪽이 다른 쪽의 지시를 가져간다.
 */
internal sealed interface OnboardingFlowSideEffect : SideEffect {
    data object LaunchProfile : OnboardingFlowSideEffect

    /** [roomId]가 있으면 그 방을 고치는 폼을, 없으면 빈 폼을 연다. */
    data class LaunchRoomForm(
        val roomId: String?,
    ) : OnboardingFlowSideEffect

    data class NavigateToInvite(
        val roomId: String,
    ) : OnboardingFlowSideEffect

    data object NavigateToTutorial : OnboardingFlowSideEffect

    data object NavigateToHome : OnboardingFlowSideEffect

    /** 초대로 참여한 방의 상세를 연다. */
    data class NavigateToHomeWithRoom(
        val roomId: String,
    ) : OnboardingFlowSideEffect

    /**
     * 참여할 수 없다는 안내와 함께 홈을 연다. [inviteCode]는 메인이 지울 초대이고, 이미 지웠으면 빈 문자열이다.
     */
    data class NavigateToHomeWithUnavailableInvite(
        val inviteCode: String,
    ) : OnboardingFlowSideEffect
}
