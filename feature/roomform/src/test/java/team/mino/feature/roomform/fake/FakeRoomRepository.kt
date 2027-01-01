@file:OptIn(ExperimentalTime::class)

package team.mino.feature.roomform.fake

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
import team.mino.core.errorhandling.MinoDomainException
import kotlin.time.ExperimentalTime

/** 조회, 만들기, 편집의 결과와 끝나는 시점을 테스트가 정한다. 폼이 쓰지 않는 함수는 부르면 실패한다. */
internal class FakeRoomRepository : RoomRepository {
    /** [getRoom]이 돌려줄 방. */
    var room: Room = testRoom()

    /** [createRoom]이 만든 방에 붙일 ID. */
    var newRoomId: String = "new-room"

    /** 값이 있으면 그 요청이 이 예외로 실패한다. */
    var getFailure: MinoDomainException? = null
    var createFailure: MinoDomainException? = null
    var updateFailure: MinoDomainException? = null

    /** 값이 있으면 모든 요청이 이것이 끝날 때까지 기다린다. */
    var gate: CompletableDeferred<Unit>? = null

    val requestedRoomIds = mutableListOf<String>()
    val createdDrafts = mutableListOf<RoomDraft>()
    val updatedDrafts = mutableListOf<Pair<String, RoomDraft>>()

    override suspend fun getRoom(roomId: String): Room {
        requestedRoomIds += roomId
        respond(getFailure)
        return room
    }

    override suspend fun createRoom(draft: RoomDraft): Room {
        createdDrafts += draft
        respond(createFailure)
        return testRoom(id = newRoomId, name = draft.name, description = draft.description, color = draft.color)
    }

    override suspend fun updateRoom(
        roomId: String,
        draft: RoomDraft,
    ): Room {
        updatedDrafts += roomId to draft
        respond(updateFailure)
        return testRoom(id = roomId, name = draft.name, description = draft.description, color = draft.color)
    }

    private suspend fun respond(failure: MinoDomainException?) {
        gate?.await()
        failure?.let { throw it }
    }

    override fun observeMyRooms(): Flow<List<Room>> = notUsed()

    override suspend fun getRooms(placeId: String?): List<RoomSummary> = notUsed()

    override suspend fun getMembers(roomId: String): List<RoomMember> = notUsed()

    override suspend fun createInvitation(roomId: String): String = notUsed()

    override suspend fun leaveRoom(roomId: String): Unit = notUsed()

    override suspend fun transferOwner(
        roomId: String,
        nextOwnerId: String,
    ): Unit = notUsed()

    private fun notUsed(): Nothing = error("공동방 폼은 이 함수를 쓰지 않는다.")
}

internal fun testRoom(
    id: String = "room-1",
    name: String = "민호야 잘하자",
    description: String = "팀 회식 장소 모음",
    color: RoomColor = RoomColor.CYAN,
): Room =
    Room(
        id = id,
        name = name,
        description = description,
        color = color,
        ownerId = "owner-1",
        isPersonal = false,
        placeCount = 0,
        thumbnail = RoomThumbnail.ColorAndCharacter(color = null),
        memberSummary = RoomMemberSummary(visibleAvatars = emptyList(), overflowCount = 0),
        lastPlaceSavedAt = null,
        commentCount = 0,
    )
