package team.mino.feature.roomform.entry.model

import androidx.compose.runtime.Immutable
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.domain.model.LoginAccountKind

/** 폼을 열기 직전에 마친 로그인. 폼이 완료 안내의 문구를 고르는 근거다. */
@Immutable
internal data class LoginNotice(
    val provider: SocialProvider,
    val accountKind: LoginAccountKind,
)
