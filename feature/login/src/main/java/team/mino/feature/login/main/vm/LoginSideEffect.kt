package team.mino.feature.login.main.vm

import team.mino.core.common.android.architecture.SideEffect

internal sealed interface LoginSideEffect : SideEffect {
    /** 이 화면을 마친다. 어디로 이어갈지는 로그인 화면을 연 호출자가 정한다. */
    data object Finish : LoginSideEffect
}
