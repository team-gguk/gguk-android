package team.mino.core.domain.repository

/**
 * 아직 참여를 처리하지 못한 초대 하나의 저장·조회 계약.
 *
 * 로컬 저장 실패는 도메인 예외로 바꾸지 않고 그대로 던진다. 부르는 시점은
 * `docs/specs/splash-screen/contracts/invitation-acceptance.md` §1이 소유한다.
 */
interface PendingInvitationRepository {
    /** 기억한 초대 코드. 없으면 `null`이다. */
    suspend fun getInviteCode(): String?

    /** [inviteCode]를 기억한다. 하나만 기억하므로 앞의 초대를 덮어쓴다. */
    suspend fun remember(inviteCode: String)

    /**
     * 기억한 초대가 [inviteCode]와 같을 때만 지운다. 참여하는 사이 다른 링크를 눌렀으면 새 초대가 남는다.
     */
    suspend fun forget(inviteCode: String)

    /** 어떤 초대를 기억했든 지운다. */
    suspend fun clear()
}
