package team.mino.feature.onboarding.login.vm

import team.mino.core.common.android.architecture.SideEffect

internal sealed interface LoginSideEffect : SideEffect {
    /** 이 스텝을 마치고 프로필 설정으로 넘어간다. 어디로 갈지는 플로우 ViewModel이 정한다. */
    data object Finish : LoginSideEffect
}
