package team.mino.feature.onboarding.fake

import kotlinx.coroutines.CompletableDeferred
import team.mino.core.domain.model.InvitationPreview
import team.mino.core.domain.repository.RoomInvitationRepository

/** 초대마다 다른 방([roomIdOf])에 참여시키는 [RoomInvitationRepository] 테스트 더블. */
internal class FakeRoomInvitationRepository(
    private val callLog: CallLog,
) : RoomInvitationRepository {
    /** 값이 있으면 참여 대신 이 예외를 던진다. */
    var failure: Throwable? = null

    /** 값이 있으면 이것이 완료될 때까지 응답하지 않는다. */
    var gate: CompletableDeferred<Unit>? = null

    /** 응답하기 직전에 부른다. 요청하는 사이 세션이 끝나는 상황을 만든다. */
    var beforeResponse: () -> Unit = {}

    override suspend fun issueInviteCode(roomId: String): String = error("unused")

    override suspend fun previewInvitation(inviteCode: String): InvitationPreview {
        callLog.record(Call.PreviewInvitation(inviteCode))
        gate?.await()
        beforeResponse()
        failure?.let { throw it }
        return InvitationPreview(roomId = roomIdOf(inviteCode))
    }

    override suspend fun joinRoom(
        roomId: String,
        inviteCode: String,
    ) {
        callLog.record(Call.JoinRoom(roomId, inviteCode))
    }

    companion object {
        fun roomIdOf(inviteCode: String): String = "room-of-$inviteCode"
    }
}
