package team.mino.feature.splash.main.vm

/** 초대받은 방에 참여하지 못한 이유. 사용자가 할 일이 달라 확인창의 문구를 가른다. */
internal enum class JoinFailure {
    /** 인터넷이 끊겼다. */
    NETWORK,

    /** 그 밖의 일시적 실패. */
    TEMPORARY,
}
