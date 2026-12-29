package team.mino.feature.splash.main.vm

import team.mino.core.common.android.architecture.Intent
import team.mino.core.common.ui.component.login.SocialProvider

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

    /** 로그인 화면이 세션을 확보하고 닫혔다. [inviteCode]는 [Start]와 같은 값이다. */
    data class LoginFinished(val inviteCode: String? = null) : SplashIntent

    /** 공동방 참여 로그인 시트의 소셜 버튼. 실제 로그인은 연결 전이라 수단과 무관하게 성공으로 본다. */
    data class SocialLoginClicked(val provider: SocialProvider) : SplashIntent

    /** 로그인 시트의 [나중에 할게요]·딤 탭·뒤로가기. 참여하지 않고 평소 진입으로 간다. */
    data object LoginSheetDismissed : SplashIntent
}
