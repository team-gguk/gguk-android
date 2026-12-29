package team.mino.feature.splash.main.vm

import team.mino.core.common.android.architecture.Intent

internal sealed interface SplashIntent : Intent {
    /**
     * 화면 최초 진입(콜드 스타트) 1회. 스플래시는 사용자 입력을 소비하지 않는다.
     *
     * @param inviteCode App Links(`gguk.org/r/{code}`)로 들어왔을 때의 초대 코드 후보. 일반 진입이면
     *  `null`이다 — 해석(미리보기·참여)은 [team.mino.feature.splash.main.vm.SplashViewModel]이 한다.
     * @param skipsMinimumExposure 세션이 끝나 다시 열렸는지. 참이면 로그인 화면으로 갈 때 최소 노출을 생략한다.
     */
    data class Start(
        val inviteCode: String? = null,
        val skipsMinimumExposure: Boolean = false,
    ) : SplashIntent

    /** 로그인 화면이 세션을 확보하고 닫혔다. 둘러보기를 골라 비회원일 수 있다. [inviteCode]는 [Start]와 같은 값이다. */
    data class LoginFinished(val inviteCode: String? = null) : SplashIntent
}
