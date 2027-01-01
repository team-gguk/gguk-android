@file:OptIn(ExperimentalTime::class)

package team.mino.feature.onboarding.fake

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import team.mino.core.domain.model.Room
import team.mino.core.domain.model.RoomColor
import team.mino.core.domain.model.RoomDraft
import team.mino.core.domain.model.RoomMember
import team.mino.core.domain.model.RoomMemberSummary
import team.mino.core.domain.model.RoomSummary
import team.mino.core.domain.model.RoomThumbnail
import team.mino.core.domain.repository.RoomRepository
import kotlin.time.ExperimentalTime

/** 온보딩은 참여한 방이 남아 있는지만 묻는다. [getRoom] 밖의 함수를 부르면 터진다. */
internal class FakeRoomRepository(
    private val callLog: CallLog,
) : RoomRepository {
    /** 값이 있으면 [getRoom]이 이 예외를 던진다. */
    var failure: Throwable? = null

    /** 값이 있으면 [getRoom]이 이것이 완료될 때까지 응답하지 않는다. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun getRoom(roomId: String): Room {
        callLog.record(Call.GetRoom(roomId))
        gate?.await()
        failure?.let { throw it }
        return Room(
            id = roomId,
            name = "초대받은 방",
            description = "",
            color = RoomColor.GRAY,
            ownerId = "owner",
            isPersonal = false,
            placeCount = 0,
            thumbnail = RoomThumbnail.ColorAndCharacter(color = null),
            memberSummary = RoomMemberSummary(visibleAvatars = emptyList(), overflowCount = 0),
            lastPlaceSavedAt = null,
            commentCount = 0,
        )
    }

    override fun observeMyRooms(): Flow<List<Room>> = error("unused")

    override suspend fun getRooms(placeId: String?): List<RoomSummary> = error("unused")

    override suspend fun createRoom(draft: RoomDraft): Room = error("unused")

    override suspend fun updateRoom(
        roomId: String,
        draft: RoomDraft,
    ): Room = error("unused")

    override suspend fun getMembers(roomId: String): List<RoomMember> = error("unused")

    override suspend fun createInvitation(roomId: String): String = error("unused")

    override suspend fun leaveRoom(roomId: String): Unit = error("unused")

    override suspend fun transferOwner(
        roomId: String,
        nextOwnerId: String,
    ): Unit = error("unused")
}
