package team.mino.core.data.datasource

/**
 * 쓰기 함수는 그 기록을 적은 세션의 ID를 값과 **한 번의 저장으로** 함께 적는다. 나눠 적으면 그 사이에
 * 앱이 꺼졌을 때 이전 세션의 ID가 붙은 기록이 남는다.
 */
internal interface OnboardingProgressLocalDataSource {
    /** 저장된 다섯 값을 한 번에 읽는다. 관찰하지 않는다 — 읽는 시점은 온보딩 진입과 스플래시 분기뿐이다. */
    suspend fun getProgress(): OnboardingProgressEntry

    /** 마지막으로 머무른 스텝의 이름을 덮어쓴다. */
    suspend fun setLastStepName(
        stepName: String,
        sessionId: String,
    )

    /** 온보딩에서 만든 공동방 id를 덮어쓴다. */
    suspend fun setCreatedRoomId(
        roomId: String,
        sessionId: String,
    )

    /** 초대 딥링크로 자동 참여한 방 id를 덮어쓴다. */
    suspend fun setInvitedRoomId(
        roomId: String,
        sessionId: String,
    )

    /** 완료 표시를 세운다. */
    suspend fun markCompleted(sessionId: String)

    /** 저장된 다섯 값을 한 번에 지운다. */
    suspend fun clear()
}
