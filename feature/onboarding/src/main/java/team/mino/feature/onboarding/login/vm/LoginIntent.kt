package team.mino.feature.onboarding.login.vm

import team.mino.core.common.android.architecture.Intent
import team.mino.core.common.ui.component.login.SocialProvider

internal sealed interface LoginIntent : Intent {
    /** 소셜 로그인 버튼. 실제 SDK·토큰은 연결 전이라 수단과 무관하게 성공으로 본다. */
    data class SocialLoginClicked(
        val provider: SocialProvider,
    ) : LoginIntent

    /** [로그인 없이 둘러보기]. 기존 프로필 설정으로 이어간다. */
    data object BrowseClicked : LoginIntent
}
