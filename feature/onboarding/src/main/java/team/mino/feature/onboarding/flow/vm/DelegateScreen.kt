package team.mino.feature.onboarding.flow.vm

/** 온보딩이 결과를 받으려고 여는 다른 feature의 화면. */
internal enum class DelegateScreen {
    PROFILE,

    /** 새 방을 만드는 공동방 폼. */
    ROOM_CREATE,

    /** 온보딩에서 만든 방을 고치는 공동방 폼. */
    ROOM_EDIT,
}
