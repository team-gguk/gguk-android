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
import team.mino.core.domain.repository.SessionRepository

/** 조건은 `docs/specs/splash-screen/contracts/splash-entry-decision.md` §4가 소유한다. */
class ResolveLocalSplashEntryUseCaseTest {
    private val sessionRepository = FakeSessionRepository()
    private val onboardingProgressRepository = FakeOnboardingProgressRepository()
    private val resolveLocalSplashEntry =
        ResolveLocalSplashEntryUseCase(
            sessionRepository = sessionRepository,
            onboardingProgressRepository = onboardingProgressRepository,
        )

    @Test
    fun `TS-016 회원이 지금 세션으로 온보딩을 마쳤으면 Main이다`() =
        runTest {
            arrange(
                state = SessionState.Active(type = SessionType.MEMBER, id = CURRENT_SESSION_ID),
                progress = completedBy(CURRENT_SESSION_ID),
            )

            assertEquals(SplashEntry.Main, resolveLocalSplashEntry())
        }

    @Test
    fun `TS-016 비회원이 지금 세션으로 온보딩을 마쳤으면 Main이다`() =
        runTest {
            arrange(
                state = SessionState.Active(type = SessionType.GUEST, id = CURRENT_SESSION_ID),
                progress = completedBy(CURRENT_SESSION_ID),
            )

            assertEquals(SplashEntry.Main, resolveLocalSplashEntry())
        }

    @Test
    fun `FR-011 다른 세션으로 마친 기록이면 null이다`() =
        runTest {
            arrange(progress = completedBy("session-previous"))

            assertNull(resolveLocalSplashEntry())
        }

    @Test
    fun `FR-011 세션 ID가 없는 마친 기록이면 null이다`() =
        runTest {
            arrange(progress = completedBy(null))

            assertNull(resolveLocalSplashEntry())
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

            assertNull(resolveLocalSplashEntry())
        }

    @Test
    fun `FR-012 세션이 없으면 마친 기록이 있어도 null이다`() =
        runTest {
            for (sessionId in listOf(CURRENT_SESSION_ID, null)) {
                arrange(state = SessionState.None, progress = completedBy(sessionId))

                assertNull("sessionId=$sessionId", resolveLocalSplashEntry())
            }
        }

    @Test
    fun `TS-022 예전 세션을 이어받기 전이면 마친 기록이 있어도 null이다`() =
        runTest {
            for (sessionId in listOf(CURRENT_SESSION_ID, null)) {
                arrange(state = SessionState.LegacyPending, progress = completedBy(sessionId))

                assertNull("sessionId=$sessionId", resolveLocalSplashEntry())
            }
        }

    private fun arrange(
        state: SessionState = SessionState.Active(type = SessionType.MEMBER, id = CURRENT_SESSION_ID),
        progress: OnboardingProgress,
    ) {
        sessionRepository.state = state
        onboardingProgressRepository.progress = progress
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

    private companion object {
        const val CURRENT_SESSION_ID = "session-current"

        fun notExpected(): Nothing = throw AssertionError("로컬 판정은 값을 읽기만 해야 한다")
    }
}
