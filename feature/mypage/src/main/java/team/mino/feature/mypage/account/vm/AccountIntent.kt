package team.mino.feature.mypage.account.vm

import team.mino.core.common.android.architecture.Intent
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.domain.model.LoginMethod

internal sealed interface AccountIntent : Intent {
    data object OnScreenResumed : AccountIntent

    data object OnBackClick : AccountIntent

    data object OnRetryClick : AccountIntent

    data object OnAddMethodClick : AccountIntent

    /** 추가 창이 연결을 마치고 닫혔다. [provider]는 이미 연결돼 있던 수단이면 `null`이다. */
    data class OnMethodAdded(val provider: SocialProvider?) : AccountIntent

    data class OnUnlinkClick(val method: LoginMethod) : AccountIntent

    data object OnSignOutClick : AccountIntent

    data object OnWithdrawClick : AccountIntent

    data object OnDialogConfirmed : AccountIntent

    data object OnDialogDismissed : AccountIntent
}
