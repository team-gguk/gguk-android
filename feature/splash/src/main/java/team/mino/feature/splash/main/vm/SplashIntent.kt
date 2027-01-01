package team.mino.feature.splash.main.vm

import team.mino.core.common.android.architecture.Intent

internal sealed interface SplashIntent : Intent {
    /**
     * 화면이 처음 열렸다.
     *
     * @param skipsMinimumExposure 세션이 끝나 다시 열렸는지. 참이면 로그인 화면으로 갈 때 최소 노출을 생략한다.
     */
    data class Start(
        val skipsMinimumExposure: Boolean = false,
    ) : SplashIntent

    /** 로그인 화면이 세션을 확보하고 닫혔다. 둘러보기를 골라 비회원일 수 있다. */
    data object LoginFinished : SplashIntent
}
