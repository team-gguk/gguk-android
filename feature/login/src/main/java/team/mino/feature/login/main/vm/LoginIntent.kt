package team.mino.feature.login.main.vm

import team.mino.core.common.android.architecture.Intent
import team.mino.core.common.ui.component.login.SocialProvider

internal sealed interface LoginIntent : Intent {
    /** 소셜 로그인 버튼. 실제 로그인이 연결되기 전까지는 아무 일도 하지 않는다. */
    data class SocialLoginClicked(
        val provider: SocialProvider,
    ) : LoginIntent

    /** 둘러보기와 실패 대화상자의 [다시 시도]. 비회원 세션을 발급받아 이어간다. */
    data object BrowseClicked : LoginIntent

    /** 실패 대화상자를 닫는다. 로그인 화면에 머문다. */
    data object BrowseErrorDismissed : LoginIntent
}
