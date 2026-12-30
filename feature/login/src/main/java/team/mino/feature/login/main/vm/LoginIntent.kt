package team.mino.feature.login.main.vm

import team.mino.core.common.android.architecture.Intent
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.feature.login.auth.SocialLoginOutcome

internal sealed interface LoginIntent : Intent {
    /** 소셜 로그인 버튼. */
    data class SocialLoginClicked(
        val provider: SocialProvider,
    ) : LoginIntent

    /** [LoginSideEffect.RequestIdToken]으로 연 인증이 끝났다. */
    data class SocialLoginFinished(
        val outcome: SocialLoginOutcome,
    ) : LoginIntent

    /** 둘러보기와 실패 대화상자의 [다시 시도]. 비회원 세션을 발급받아 이어간다. */
    data object BrowseClicked : LoginIntent

    /** 둘러보기 실패 대화상자를 닫는다. 로그인 화면에 머문다. */
    data object BrowseErrorDismissed : LoginIntent

    /** 초대 확인 대화상자의 [계속 둘러보기]. */
    data object InviteBrowseConfirmed : LoginIntent

    /** 초대 확인 대화상자를 닫는다. [로그인하기]도 같다. */
    data object InviteConfirmDismissed : LoginIntent

    /** 기록 옮기기 실패 대화상자의 [다시 시도]. 받아 둔 토큰은 만료됐을 수 있어 인증부터 다시 한다. */
    data object MigrationRetryClicked : LoginIntent

    /** 기록 옮기기 실패 대화상자의 [나중에 하기]. */
    data object MigrationErrorDismissed : LoginIntent

    /** 프로필 확인 실패 대화상자의 [다시 시도]. 로그인은 되풀이하지 않는다. */
    data object ProfileCheckRetryClicked : LoginIntent
}
