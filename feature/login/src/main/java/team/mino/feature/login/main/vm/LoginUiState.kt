package team.mino.feature.login.main.vm

import team.mino.core.common.android.architecture.UiState
import team.mino.core.errorhandling.MinoDomainException

/**
 * 첫 로그인 화면의 상태.
 *
 * @property browseError 비회원 세션을 발급받지 못한 이유. 값이 있는 동안 실패 대화상자가 떠 있다.
 */
internal data class LoginUiState(
    val browseError: MinoDomainException? = null,
) : UiState
