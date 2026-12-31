package team.mino.core.domain.usecase

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import team.mino.core.domain.model.InvitationAcceptance
import team.mino.core.domain.model.InvitationPreview
import team.mino.core.domain.repository.RoomInvitationRepository
import team.mino.core.errorhandling.MinoDomainException
import java.io.IOException

/** 결과의 분류는 `docs/specs/splash-screen/contracts/invitation-acceptance.md` §2가 소유한다. */
class AcceptInvitationUseCaseTest {
    @Test
    fun `FR-018 EC-009 서버가 참여를 받아들이면 이미 멤버였는지와 관계없이 그 방의 Joined다`() =
        runTest {
            val repository = FakeAcceptInvitationRepository()

            val result = acceptInvitationWith(repository)

            assertEquals(InvitationAcceptance.Joined(ROOM_ID), result)
            assertEquals(INVITE_CODE, repository.previewRequestedCode)
            assertEquals(ROOM_ID, repository.joinRequestedRoomId)
            assertEquals(INVITE_CODE, repository.joinRequestedCode)
        }

    @Test
    fun `TS-028 미리보기가 400, 403, 404로 거절되면 참여를 부르지 않고 Unavailable이다`() =
        runTest {
            UNAVAILABLE_CODES.forEach { code ->
                val repository = FakeAcceptInvitationRepository(previewFailure = httpFailure(code))

                val result = acceptInvitationWith(repository)

                assertEquals("HTTP $code", InvitationAcceptance.Unavailable, result)
                assertNull("HTTP $code", repository.joinRequestedRoomId)
            }
        }

    @Test
    fun `TS-028 참여가 400, 403, 404로 거절되면 Unavailable이다`() =
        runTest {
            UNAVAILABLE_CODES.forEach { code ->
                val repository = FakeAcceptInvitationRepository(joinFailure = httpFailure(code))

                val result = acceptInvitationWith(repository)

                assertEquals("HTTP $code", InvitationAcceptance.Unavailable, result)
            }
        }

    @Test
    fun `TS-029 미리보기에서 연결이 끊기면 받은 예외를 그대로 던진다`() =
        runTest {
            val failure = MinoDomainException.Network(IOException())

            val thrown = failureOf(FakeAcceptInvitationRepository(previewFailure = failure))

            assertSame(failure, thrown)
        }

    @Test
    fun `TS-029 참여에서 연결이 끊기면 받은 예외를 그대로 던진다`() =
        runTest {
            val failure = MinoDomainException.Network(IOException())

            val thrown = failureOf(FakeAcceptInvitationRepository(joinFailure = failure))

            assertSame(failure, thrown)
        }

    @Test
    fun `TS-036 미리보기가 401이나 그 밖의 코드로 실패하면 받은 예외를 그대로 던진다`() =
        runTest {
            RETHROWN_CODES.forEach { code ->
                val failure = httpFailure(code)

                val thrown = failureOf(FakeAcceptInvitationRepository(previewFailure = failure))

                assertSame("HTTP $code", failure, thrown)
            }
        }

    @Test
    fun `TS-036 참여가 401이나 그 밖의 코드로 실패하면 받은 예외를 그대로 던진다`() =
        runTest {
            RETHROWN_CODES.forEach { code ->
                val failure = httpFailure(code)

                val thrown = failureOf(FakeAcceptInvitationRepository(joinFailure = failure))

                assertSame("HTTP $code", failure, thrown)
            }
        }

    private suspend fun acceptInvitationWith(repository: RoomInvitationRepository): InvitationAcceptance {
        val acceptInvitation = AcceptInvitationUseCase(JoinRoomByInviteCodeUseCase(repository))
        return acceptInvitation(INVITE_CODE)
    }

    private suspend fun failureOf(repository: RoomInvitationRepository): Throwable? =
        try {
            acceptInvitationWith(repository)
            null
        } catch (e: MinoDomainException) {
            e
        }

    private fun httpFailure(code: Int) = MinoDomainException.Http(code = code, cause = IOException())

    private companion object {
        const val INVITE_CODE = "AB12CD"
        val UNAVAILABLE_CODES = listOf(400, 403, 404)
        val RETHROWN_CODES = listOf(401, 429, 500, 503)
    }
}

private const val ROOM_ID = "room-9"

private class FakeAcceptInvitationRepository(
    private val previewFailure: Throwable? = null,
    private val joinFailure: Throwable? = null,
) : RoomInvitationRepository {
    var previewRequestedCode: String? = null
    var joinRequestedRoomId: String? = null
    var joinRequestedCode: String? = null

    override suspend fun issueInviteCode(roomId: String): String = error("not used in this test")

    override suspend fun previewInvitation(inviteCode: String): InvitationPreview {
        previewRequestedCode = inviteCode
        previewFailure?.let { throw it }
        return InvitationPreview(roomId = ROOM_ID)
    }

    override suspend fun joinRoom(
        roomId: String,
        inviteCode: String,
    ) {
        joinRequestedRoomId = roomId
        joinRequestedCode = inviteCode
        joinFailure?.let { throw it }
    }
}
