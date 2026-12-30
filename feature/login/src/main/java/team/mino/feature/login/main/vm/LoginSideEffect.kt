package team.mino.feature.login.main.vm

import team.mino.core.common.android.architecture.SideEffect
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.domain.model.LoginAccountKind
import team.mino.core.domain.model.SessionEndReason

internal sealed interface LoginSideEffect : SideEffect {
    /** 둘러보기로 이 화면을 마친다. 어디로 이어갈지는 로그인을 연 호출자가 정한다. */
    data object Finish : LoginSideEffect

    /** 로그인해서 이 화면을 마친다. 열렸을 때 이미 회원이었으면 [provider]가 `null`이다. */
    data class FinishWithLogin(
        val provider: SocialProvider?,
        val hasProfile: Boolean,
        val accountKind: LoginAccountKind,
    ) : LoginSideEffect

    /** 수단 추가를 마친다. 같은 종류가 이미 연결돼 있었으면 [provider]가 `null`이다. */
    data class FinishWithLink(
        val provider: SocialProvider?,
    ) : LoginSideEffect

    /** 인증 화면을 열어 달라. 결과는 [LoginIntent.SocialLoginFinished]로 돌려받는다. */
    data class RequestIdToken(
        val provider: SocialProvider,
    ) : LoginSideEffect

    /** 로그인하지 못했음을, 수단 추가에서는 추가하지 못했음을 스낵바로 알린다. */
    data class ShowLoginFailed(
        val isNetwork: Boolean,
    ) : LoginSideEffect

    /** 추가하려는 수단을 다른 꾹 계정에서 쓰고 있음을 스낵바로 알린다. */
    data object ShowUsedByOtherAccount : LoginSideEffect

    /** 앞선 세션이 끝난 이유를 스낵바로 한 번 알린다. */
    data class ShowSessionEnded(
        val reason: SessionEndReason,
    ) : LoginSideEffect
}
