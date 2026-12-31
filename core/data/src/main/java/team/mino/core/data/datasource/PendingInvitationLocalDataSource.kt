package team.mino.core.data.datasource

/** 아직 참여를 처리하지 못한 초대 코드 하나의 로컬 저장소. */
internal interface PendingInvitationLocalDataSource {
    /** 저장한 초대 코드. 없으면 `null`이다. */
    suspend fun getInviteCode(): String?

    suspend fun setInviteCode(inviteCode: String)

    /** 저장된 값이 [inviteCode]와 같을 때만 지운다. 비교와 삭제가 한 번의 저장으로 끝난다. */
    suspend fun removeInviteCodeIfSame(inviteCode: String)

    suspend fun clear()
}
