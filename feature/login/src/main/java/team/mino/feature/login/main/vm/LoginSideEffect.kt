package team.mino.feature.login.main.vm

import team.mino.core.common.android.architecture.SideEffect
import team.mino.core.domain.model.SessionEndReason

internal sealed interface LoginSideEffect : SideEffect {
    /** 이 화면을 마친다. 어디로 이어갈지는 로그인 화면을 연 호출자가 정한다. */
    data object Finish : LoginSideEffect

    /** 앞선 세션이 끝난 이유를 스낵바로 한 번 알린다. */
    data class ShowSessionEnded(
        val reason: SessionEndReason,
    ) : LoginSideEffect
}
