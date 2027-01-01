package team.mino.feature.splash.main.vm

import team.mino.core.common.android.architecture.Intent

internal sealed interface SplashIntent : Intent {
    /**
     * 화면이 처음 열렸다.
     *
     * @param inviteCode 이번 실행을 연 초대 링크의 코드. 초대 링크로 열리지 않았으면 `null`이다.
     * @param skipsMinimumExposure 세션이 끝나 다시 열렸는지. 참이면 로그인 화면으로 갈 때 최소 노출을 생략한다.
     */
    data class Start(
        val inviteCode: String?,
        val skipsMinimumExposure: Boolean = false,
    ) : SplashIntent

    /** 로그인 화면이 세션을 확보하고 닫혔다. 둘러보기를 골라 비회원일 수 있다. */
    data object LoginFinished : SplashIntent

    /** 참여하지 못했다는 확인창에서 [다시 시도]를 눌렀다. */
    data object JoinRetryClicked : SplashIntent

    /** 참여하지 못했다는 확인창에서 [나중에 하기]나 뒤로가기를 눌렀다. */
    data object JoinLaterClicked : SplashIntent
}
