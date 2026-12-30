package team.mino.feature.login.main.vm

import team.mino.core.common.android.architecture.UiState
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.errorhandling.MinoDomainException
import team.mino.feature.login.main.model.LoginEntry

/**
 * 로그인 화면과 로그인 시트의 상태.
 *
 * @property providers 시트에 보일 수단. 수단 추가에서만 전달받은 것으로 좁힌다.
 * @property loadingProvider 버튼에 진행 표시를 그릴 수단. 로그인이 길어질 때만 채운다.
 * @property isBrowseLoading 둘러보기 버튼에 진행 표시를 그릴지. 비회원 세션 발급이 길어질 때만 켠다.
 * @property isMigrating 비회원의 기록을 옮기는 중임을 화면 가운데에 보일지. 로그인이 길어질 때만 켠다.
 * @property browseError 비회원 세션을 발급받지 못한 이유. 값이 있는 동안 실패 대화상자가 떠 있다.
 * @property migrationFailedProvider 기록을 옮기지 못한 로그인의 수단. 값이 있는 동안 실패 대화상자가 떠 있다.
 * @property profileCheckError 로그인한 계정의 프로필을 확인하지 못한 이유. 값이 있는 동안 실패 대화상자가 떠 있다.
 */
internal data class LoginUiState(
    val entry: LoginEntry = LoginEntry.Start,
    val step: LoginStep = LoginStep.Idle,
    val providers: List<SocialProvider> = SocialProvider.entries,
    val loadingProvider: SocialProvider? = null,
    val isBrowseLoading: Boolean = false,
    val isMigrating: Boolean = false,
    val isInviteConfirmVisible: Boolean = false,
    val browseError: MinoDomainException? = null,
    val migrationFailedProvider: SocialProvider? = null,
    val profileCheckError: MinoDomainException? = null,
) : UiState {
    val isInProgress: Boolean get() = step != LoginStep.Idle
    val isMigrationFailed: Boolean get() = migrationFailedProvider != null
    val isProfileCheckFailed: Boolean get() = profileCheckError != null
}

/** 로그인의 단계. [Idle]이 아니면 다른 로그인, 둘러보기, 닫기를 받지 않는다. */
internal sealed interface LoginStep {
    data object Idle : LoginStep

    /** 인증 화면에서 ID 토큰을 기다린다. */
    data class Authenticating(
        val provider: SocialProvider,
    ) : LoginStep

    /** 서버에 로그인한다. 비회원의 기록도 이때 옮겨진다. 수단 추가에서는 지금 계정에 수단을 연결한다. */
    data class SigningIn(
        val provider: SocialProvider,
    ) : LoginStep

    /** 이미 회원이다. 프로필 유무만 남았고, 확인하지 못해도 이 단계에 머문다. */
    data object ConfirmingProfile : LoginStep
}
