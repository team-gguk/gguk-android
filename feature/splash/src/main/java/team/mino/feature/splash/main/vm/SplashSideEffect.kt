package team.mino.feature.splash.main.vm

import team.mino.core.common.android.architecture.SideEffect

internal sealed interface SplashSideEffect : SideEffect {
    /** 로그인 화면을 결과 받는 형태로 연다. 세션을 확보하고 돌아오면 [SplashIntent.LoginFinished]로 판정을 이어간다. */
    data class OpenLogin(val hasInvite: Boolean) : SplashSideEffect

    data class OpenOnboarding(val fromInviteLink: Boolean) : SplashSideEffect

    /** [startTab]은 메인만 뜻을 아는 탭 이름이다. `null`이면 홈에서 시작한다. */
    data class OpenMain(val startTab: String?) : SplashSideEffect

    /** 초대로 참여한 방의 상세를 연다. */
    data class OpenInvitedRoom(val roomId: String) : SplashSideEffect

    /** 홈을 열고 참여할 수 없는 초대라고 알린다. 기억한 초대는 메인이 안내할 때 지운다. */
    data class OpenHomeWithUnavailableInvite(val inviteCode: String) : SplashSideEffect
}
