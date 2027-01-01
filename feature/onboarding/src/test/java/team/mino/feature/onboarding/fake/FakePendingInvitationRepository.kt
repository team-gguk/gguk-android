package team.mino.feature.onboarding.fake

import team.mino.core.domain.repository.PendingInvitationRepository

/** 값을 간직하는 [PendingInvitationRepository] 테스트 더블. 지운 호출은 [CallLog]에 함께 적는다. */
internal class FakePendingInvitationRepository(
    private val callLog: CallLog,
) : PendingInvitationRepository {
    /** 지금 기억한 초대. 온보딩 밖에서 바뀐 상황은 테스트가 직접 넣어 만든다. */
    var inviteCode: String? = null

    /** 값이 있으면 [forget]이 이 예외를 던진다. 호출은 남고 초대는 지워지지 않는다. */
    var forgetFailure: Throwable? = null

    /** 값이 있으면 [getInviteCode]가 이 예외를 던진다. */
    var readFailure: Throwable? = null

    override suspend fun getInviteCode(): String? {
        readFailure?.let { throw it }
        return inviteCode
    }

    override suspend fun remember(inviteCode: String): Unit = error("온보딩은 초대를 기억하지 않는다")

    override suspend fun forget(inviteCode: String) {
        callLog.record(Call.ForgetInvitation(inviteCode))
        forgetFailure?.let { throw it }
        if (this.inviteCode == inviteCode) this.inviteCode = null
    }

    override suspend fun clear() {
        callLog.record(Call.ClearInvitation)
        inviteCode = null
    }
}
