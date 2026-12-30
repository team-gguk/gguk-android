package team.mino.feature.mypage.account.vm

import team.mino.core.common.android.architecture.UiState
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.domain.model.LoginMethod
import team.mino.core.errorhandling.MinoDomainException

/**
 * @property loginMethods 계정에 연결된 수단. 읽기 전에는 비어 있다.
 * @property loadError 수단을 읽지 못한 이유. 있으면 [loginMethods]는 지금 상태가 아닐 수 있다.
 * @property isProcessing 해제나 로그아웃을 처리하는 중인지. 시작하자마자 켜서 입력을 막는다.
 * @property isProgressVisible 처리가 길어져 진행 표시를 그릴지.
 */
internal data class AccountUiState(
    val loginMethods: List<LoginMethod> = emptyList(),
    val loadError: MinoDomainException? = null,
    val dialog: AccountDialog? = null,
    val isProcessing: Boolean = false,
    val isProgressVisible: Boolean = false,
) : UiState {
    /** 연결된 수단을 알지 못하면 무엇을 더할 수 있는지도 알 수 없어 비운다. */
    val addableProviders: List<SocialProvider>
        get() =
            if (loadError != null || loginMethods.isEmpty()) {
                emptyList()
            } else {
                SocialProvider.entries - loginMethods.mapNotNull { it.toSocialProvider() }.toSet()
            }

    /** 마지막 남은 수단은 해제할 수 없다 — 끊으려면 회원 탈퇴를 한다(SYS-014). */
    val canUnlink: Boolean
        get() = loadError == null && loginMethods.size > 1
}

internal sealed interface AccountDialog {
    data class Unlink(val method: LoginMethod) : AccountDialog

    data object SignOut : AccountDialog
}

/** 이 앱에서 연결할 수 없는 수단이면 `null`. */
private fun LoginMethod.toSocialProvider(): SocialProvider? =
    when (this) {
        LoginMethod.KAKAO -> SocialProvider.Kakao
        LoginMethod.GOOGLE -> SocialProvider.Google
        LoginMethod.APPLE -> null
    }
