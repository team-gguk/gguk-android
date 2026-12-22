package team.mino.feature.mypage.account.vm

import team.mino.core.common.android.architecture.UiState
import team.mino.core.common.ui.component.login.SocialProvider

/**
 * @property connectedProviders 계정에 연결된 수단. 실제 연동 전까지는 화면을 나가면 초기화되는 mock이다(#321).
 */
internal data class AccountUiState(
    val connectedProviders: List<SocialProvider> = listOf(SocialProvider.Kakao),
    val isAddSheetVisible: Boolean = false,
    val dialog: AccountDialog? = null,
) : UiState {
    val addableProviders: List<SocialProvider>
        get() = SocialProvider.entries - connectedProviders.toSet()

    /** 마지막 남은 수단은 해제할 수 없다 — 끊으려면 회원 탈퇴를 한다(SYS-014). */
    val canUnlink: Boolean
        get() = connectedProviders.size > 1
}

internal sealed interface AccountDialog {
    data class Unlink(val provider: SocialProvider) : AccountDialog

    data object SignOut : AccountDialog

    data object Withdraw : AccountDialog
}
