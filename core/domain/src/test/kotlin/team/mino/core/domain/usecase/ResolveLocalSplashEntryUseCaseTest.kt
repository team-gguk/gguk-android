package team.mino.core.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import team.mino.core.domain.model.OnboardingProgress
import team.mino.core.domain.model.OnboardingStep
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.model.SplashEntry
import team.mino.core.domain.repository.OnboardingProgressRepository
import team.mino.core.domain.repository.PendingInvitationRepository
import team.mino.core.domain.repository.SessionRepository

/** 조건은 `docs/specs/splash-screen/contracts/splash-entry-decision.md` §4가 소유한다. */
class ResolveLocalSplashEntryUseCaseTest {
    private val sessionRepository = FakeSessionRepository()
    private val onboardingProgressRepository = FakeOnboardingProgressRepository()
    private val pendingInvitationRepository = FakePendingInvitationRepository()
    private val resolveLocalSplashEntry =
        ResolveLocalSplashEntryUseCase(
            sessionRepository = sessionRepository,
            onboardingProgressRepository = onboardingProgressRepository,
            pendingInvitationRepository = pendingInvitationRepository,
        )

    @Test
    fun `TS-016 회원이 지금 세션으로 온보딩을 마쳤으면 Main이다`() =
        runTest {
            arrange(
                state = SessionState.Active(type = SessionType.MEMBER, id = CURRENT_SESSION_ID),
                progress = completedBy(CURRENT_SESSION_ID),
            )

            assertEquals(SplashEntry.Main, resolveLocalSplashEntry(isInviteLinkEntry = false))
        }

    @Test
    fun `TS-016 비회원이 지금 세션으로 온보딩을 마쳤으면 Main이다`() =
        runTest {
            arrange(
                state = SessionState.Active(type = SessionType.GUEST, id = CURRENT_SESSION_ID),
                progress = completedBy(CURRENT_SESSION_ID),
            )

            assertEquals(SplashEntry.Main, resolveLocalSplashEntry(isInviteLinkEntry = false))
        }

    @Test
    fun `FR-011 다른 세션으로 마친 기록이면 null이다`() =
        runTest {
            arrange(progress = completedBy("session-previous"))

            assertNull(resolveLocalSplashEntry(isInviteLinkEntry = false))
        }

    @Test
    fun `FR-011 세션 ID가 없는 마친 기록이면 null이다`() =
        runTest {
            arrange(progress = completedBy(null))

            assertNull(resolveLocalSplashEntry(isInviteLinkEntry = false))
        }

    @Test
    fun `FR-011 지금 세션의 기록이라도 온보딩을 마치지 않았으면 null이다`() =
        runTest {
            arrange(
                progress =
                    OnboardingProgress(
                        lastStep = OnboardingStep.TUTORIAL,
                        isCompleted = false,
                        sessionId = CURRENT_SESSION_ID,
                    ),
            )

            assertNull(resolveLocalSplashEntry(isInviteLinkEntry = false))
        }

    @Test
    fun `FR-012 세션이 없으면 마친 기록이 있어도 null이다`() =
        runTest {
            for (sessionId in listOf(CURRENT_SESSION_ID, null)) {
                arrange(state = SessionState.None, progress = completedBy(sessionId))

                assertNull("sessionId=$sessionId", resolveLocalSplashEntry(isInviteLinkEntry = false))
            }
        }

    @Test
    fun `TS-022 예전 세션을 이어받기 전이면 마친 기록이 있어도 null이다`() =
        runTest {
            for (sessionId in listOf(CURRENT_SESSION_ID, null)) {
                arrange(state = SessionState.LegacyPending, progress = completedBy(sessionId))

                assertNull("sessionId=$sessionId", resolveLocalSplashEntry(isInviteLinkEntry = false))
            }
        }

    @Test
    fun `FR-016 FR-018 초대 링크로 들어왔으면 온보딩을 마친 회원과 비회원 모두 null이다`() =
        runTest {
            SessionType.entries.forEach { type ->
                arrange(
                    state = SessionState.Active(type = type, id = CURRENT_SESSION_ID),
                    progress = completedBy(CURRENT_SESSION_ID),
                    inviteCode = INVITE_CODE,
                )

                assertNull("$type", resolveLocalSplashEntry(isInviteLinkEntry = true))
            }
        }

    @Test
    fun `TS-030 온보딩을 마친 회원이라도 기억한 초대가 있으면 null이다`() =
        runTest {
            arrange(progress = completedBy(CURRENT_SESSION_ID), inviteCode = INVITE_CODE)

            assertNull(resolveLocalSplashEntry(isInviteLinkEntry = false))
        }

    @Test
    fun `EC-013 온보딩을 마친 비회원은 기억한 초대가 있어도 초대를 지우지 않고 Main이다`() =
        runTest {
            arrange(
                state = SessionState.Active(type = SessionType.GUEST, id = CURRENT_SESSION_ID),
                progress = completedBy(CURRENT_SESSION_ID),
                inviteCode = INVITE_CODE,
            )

            assertEquals(SplashEntry.Main, resolveLocalSplashEntry(isInviteLinkEntry = false))
        }

    private fun arrange(
        state: SessionState = SessionState.Active(type = SessionType.MEMBER, id = CURRENT_SESSION_ID),
        progress: OnboardingProgress,
        inviteCode: String? = null,
    ) {
        sessionRepository.state = state
        onboardingProgressRepository.progress = progress
        pendingInvitationRepository.code = inviteCode
    }

    private fun completedBy(sessionId: String?) =
        OnboardingProgress(
            lastStep = OnboardingStep.TUTORIAL,
            isCompleted = true,
            sessionId = sessionId,
        )

    /** 이 판정은 로컬 값만 읽는다. 세션을 바꾸는 함수를 부르면 테스트가 실패한다. */
    private class FakeSessionRepository : SessionRepository {
        var state: SessionState = SessionState.None

        override fun observeState(): Flow<SessionState> = flowOf(state)

        override suspend fun currentState(): SessionState = state

        override suspend fun startGuestSession(): Unit = notExpected()

        override suspend fun resumeLegacySession(): Unit = notExpected()

        override suspend fun login(credential: SocialCredential): Unit = notExpected()

        override suspend fun logout(): Unit = notExpected()

        override suspend fun withdraw(): Unit = notExpected()

        override suspend fun consumeEndReason(): SessionEndReason? = notExpected()
    }

    /** 온보딩 기록을 쓰는 함수를 부르면 테스트가 실패한다. */
    private class FakeOnboardingProgressRepository : OnboardingProgressRepository {
        var progress: OnboardingProgress = OnboardingProgress()

        override suspend fun getProgress(): OnboardingProgress = progress

        override suspend fun setCurrentStep(step: OnboardingStep): Unit = notExpected()

        override suspend fun setCreatedRoomId(roomId: String): Unit = notExpected()

        override suspend fun setInvitedRoomId(roomId: String): Unit = notExpected()

        override suspend fun markCompleted(): Unit = notExpected()

        override suspend fun reset(): Unit = notExpected()
    }

    /** 초대를 지우는 것은 호출자의 일이다. 판정이 초대를 바꾸면 테스트가 실패한다. */
    private class FakePendingInvitationRepository : PendingInvitationRepository {
        var code: String? = null

        override suspend fun getInviteCode(): String? = code

        override suspend fun remember(inviteCode: String): Unit = notExpected()

        override suspend fun forget(inviteCode: String): Unit = notExpected()

        override suspend fun clear(): Unit = notExpected()
    }

    private companion object {
        const val CURRENT_SESSION_ID = "session-current"
        const val INVITE_CODE = "invite-code"

        fun notExpected(): Nothing = throw AssertionError("로컬 판정은 값을 읽기만 해야 한다")
    }
}
