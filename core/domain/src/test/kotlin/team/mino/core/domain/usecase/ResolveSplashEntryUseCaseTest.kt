package team.mino.core.domain.usecase

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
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
import team.mino.core.domain.repository.ProfileRegistrationRepository
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.errorhandling.MinoDomainException
import java.io.IOException

/**
 * 판정표, 순서, 실패의 규칙은 `docs/specs/splash-screen/contracts/splash-entry-decision.md` §1~§3이,
 * 멈춘 온보딩과 마친 기록의 뜻은 `docs/specs/splash-screen/data-model.md` §2가 소유한다.
 *
 * 세션, 프로필, 온보딩 기록의 Fake가 [calls]를 공유한다. 반환값만으로는 호출 순서와 기록 여부를 알 수 없기 때문이다.
 */
class ResolveSplashEntryUseCaseTest {
    private val calls = mutableListOf<String>()
    private val sessionRepository = FakeSessionRepository(calls)
    private val profileRegistrationRepository = FakeProfileRegistrationRepository(calls)
    private val onboardingProgressRepository = FakeOnboardingProgressRepository(calls)
    private val pendingInvitationRepository = FakePendingInvitationRepository()
    private val resolveSplashEntry =
        ResolveSplashEntryUseCase(
            sessionRepository = sessionRepository,
            profileRegistrationRepository = profileRegistrationRepository,
            onboardingProgressRepository = onboardingProgressRepository,
            pendingInvitationRepository = pendingInvitationRepository,
        )

    @Test
    fun `TS-017 세션이 없으면 서버에 묻거나 세션을 만들지 않고 Login이다`() =
        runTest {
            arrange(state = SessionState.None)

            assertEquals(LOGIN, resolveSplashEntry(isInviteLinkEntry = false))

            assertTrue(IS_REGISTERED !in calls)
            assertEquals(SessionState.None, sessionRepository.state)
        }

    @Test
    fun `FR-012 세션이 없으면 온보딩을 마친 기록이 있어도 Login이다`() =
        runTest {
            arrange(state = SessionState.None, progress = completedBy(CURRENT_SESSION_ID))

            assertEquals(LOGIN, resolveSplashEntry(isInviteLinkEntry = false))
        }

    @Test
    fun `TS-002 프로필이 없으면 회원과 비회원 모두 Onboarding이다`() =
        runTest {
            SessionType.entries.forEach { type ->
                arrange(state = activeSession(type), registered = false)

                assertEquals("$type", ONBOARDING, resolveSplashEntry(isInviteLinkEntry = false))
            }
        }

    @Test
    fun `TS-003-2 온보딩을 마친 기록이 있어도 프로필이 없으면 기록을 지우고 Onboarding이다`() =
        runTest {
            arrange(registered = false, progress = completedBy(CURRENT_SESSION_ID))

            assertEquals(ONBOARDING, resolveSplashEntry(isInviteLinkEntry = false))

            assertEquals(OnboardingProgress(), onboardingProgressRepository.progress)
            assertTrue(MARK_COMPLETED !in calls)
        }

    @Test
    fun `TS-003-1 지금 세션에서 온보딩을 멈췄으면 단계와 관계없이 Onboarding이다`() =
        runTest {
            OnboardingStep.entries.forEach { step ->
                val progress = stoppedAt(step, sessionId = CURRENT_SESSION_ID)
                arrange(progress = progress)

                assertEquals("$step", ONBOARDING, resolveSplashEntry(isInviteLinkEntry = false))
                assertEquals("$step", progress, onboardingProgressRepository.progress)
            }
        }

    @Test
    fun `FR-013 세션 ID가 없는 기록은 프로필 다음 단계에서 멈췄을 때 Onboarding이다`() =
        runTest {
            (OnboardingStep.entries - OnboardingStep.PROFILE).forEach { step ->
                val progress = stoppedAt(step, sessionId = null)
                arrange(progress = progress)

                assertEquals("$step", ONBOARDING, resolveSplashEntry(isInviteLinkEntry = false))
                assertEquals("$step", progress, onboardingProgressRepository.progress)
            }
        }

    @Test
    fun `TS-019 프로필이 있고 세션 ID가 없는 PROFILE 기록뿐이면 마친 것으로 적고 Main이다`() =
        runTest {
            arrange(progress = stoppedAt(OnboardingStep.PROFILE, sessionId = null))

            assertEquals(SplashEntry.Main, resolveSplashEntry(isInviteLinkEntry = false))

            assertTrue(MARK_COMPLETED in calls)
        }

    @Test
    fun `FR-013 다른 세션이 멈춘 기록은 단계와 관계없이 잇지 않고 Main이다`() =
        runTest {
            OnboardingStep.entries.forEach { step ->
                arrange(progress = stoppedAt(step, sessionId = PREVIOUS_SESSION_ID))

                assertEquals("$step", SplashEntry.Main, resolveSplashEntry(isInviteLinkEntry = false))
                assertTrue("$step", MARK_COMPLETED in calls)
            }
        }

    @Test
    fun `FR-004 프로필이 있고 온보딩을 마쳤으면 어느 세션의 기록이든 마친 것으로 적고 Main이다`() =
        runTest {
            listOf(CURRENT_SESSION_ID, PREVIOUS_SESSION_ID, null).forEach { sessionId ->
                arrange(progress = completedBy(sessionId))

                assertEquals("sessionId=$sessionId", SplashEntry.Main, resolveSplashEntry(isInviteLinkEntry = false))
                assertTrue("sessionId=$sessionId", MARK_COMPLETED in calls)
            }
        }

    @Test
    fun `TS-021 예전 세션은 이어받은 뒤에 프로필을 확인해 Main이다`() =
        runTest {
            arrange(state = SessionState.LegacyPending, progress = completedBy(null))
            sessionRepository.stateAfterResume = activeSession(SessionType.GUEST)

            assertEquals(SplashEntry.Main, resolveSplashEntry(isInviteLinkEntry = false))

            assertEquals(listOf(RESUME, IS_REGISTERED), calls.filter { it == RESUME || it == IS_REGISTERED })
        }

    @Test
    fun `FR-014 이어받기가 최종 거부되어 세션이 없어지면 Login이다`() =
        runTest {
            arrange(state = SessionState.LegacyPending, progress = completedBy(null))
            sessionRepository.stateAfterResume = SessionState.None

            assertEquals(LOGIN, resolveSplashEntry(isInviteLinkEntry = false))

            assertTrue(IS_REGISTERED !in calls)
        }

    @Test
    fun `FR-014 이어받기가 실패했고 세션이 없어졌으면 Login이다`() =
        runTest {
            arrange(state = SessionState.LegacyPending)
            sessionRepository.stateAfterResume = SessionState.None
            sessionRepository.resumeFailure = MinoDomainException.Auth(IOException())

            assertEquals(LOGIN, resolveSplashEntry(isInviteLinkEntry = false))
        }

    @Test
    fun `TS-022 이어받기가 실패했고 예전 세션이 남아 있으면 마친 기록이 있어도 예외를 그대로 던진다`() =
        runTest {
            domainFailures().forEach { failure ->
                arrange(state = SessionState.LegacyPending, progress = completedBy(null))
                sessionRepository.stateAfterResume = SessionState.LegacyPending
                sessionRepository.resumeFailure = failure

                assertSame(failure, failureOfResolve())
                assertTrue(IS_REGISTERED !in calls)
            }
        }

    @Test
    fun `ADR 2026-08-29 프로필 확인이 온보딩 기록을 읽는 것보다 앞선다`() =
        runTest {
            listOf(
                OnboardingProgress(),
                stoppedAt(OnboardingStep.TUTORIAL, sessionId = CURRENT_SESSION_ID),
                completedBy(CURRENT_SESSION_ID),
            ).forEach { progress ->
                arrange(progress = progress)

                resolveSplashEntry(isInviteLinkEntry = false)

                assertEquals("$progress", IS_REGISTERED, calls.first { it == IS_REGISTERED || it == GET_PROGRESS })
            }
        }

    @Test
    fun `TS-020 프로필 확인이 실패했고 세션이 없어졌으면 마친 기록이 있어도 Login이다`() =
        runTest {
            arrange(progress = completedBy(CURRENT_SESSION_ID))
            profileRegistrationRepository.failure = MinoDomainException.Auth(IOException())
            profileRegistrationRepository.onRequest = { sessionRepository.state = SessionState.None }

            assertEquals(LOGIN, resolveSplashEntry(isInviteLinkEntry = false))
        }

    @Test
    fun `FR-011 프로필 확인이 실패해도 지금 세션으로 마친 기록이 있으면 Main이다`() =
        runTest {
            domainFailures().forEach { failure ->
                arrange(progress = completedBy(CURRENT_SESSION_ID))
                profileRegistrationRepository.failure = failure

                assertEquals("$failure", SplashEntry.Main, resolveSplashEntry(isInviteLinkEntry = false))
            }
        }

    @Test
    fun `EC-004 프로필 확인이 실패했고 지금 세션으로 마친 기록이 없으면 예외를 그대로 던진다`() =
        runTest {
            listOf(
                OnboardingProgress(),
                stoppedAt(OnboardingStep.TUTORIAL, sessionId = CURRENT_SESSION_ID),
                completedBy(PREVIOUS_SESSION_ID),
                completedBy(null),
            ).forEach { progress ->
                domainFailures().forEach { failure ->
                    arrange(progress = progress)
                    profileRegistrationRepository.failure = failure

                    assertSame("$progress", failure, failureOfResolve())
                    assertEquals("$progress", progress, onboardingProgressRepository.progress)
                }
            }
        }

    @Test
    fun `FR-010 도메인 예외가 아닌 프로필 확인 실패도 그대로 던진다`() =
        runTest {
            val failure = IllegalStateException()
            arrange()
            profileRegistrationRepository.failure = failure

            assertSame(failure, failureOfResolve())
        }

    @Test
    fun `프로필 확인이 취소되면 마친 기록이 있어도 취소를 그대로 던진다`() =
        runTest {
            val cancellation = CancellationException()
            arrange(progress = completedBy(CURRENT_SESSION_ID))
            profileRegistrationRepository.failure = cancellation

            assertSame(cancellation, failureOfResolve())
        }

    @Test
    fun `FR-010 온보딩 기록을 읽지 못하면 예외를 그대로 던진다`() =
        runTest {
            val failure = IOException()
            arrange(progress = completedBy(CURRENT_SESSION_ID))
            onboardingProgressRepository.failure = failure

            assertSame(failure, failureOfResolve())
        }

    @Test
    fun `TS-023 세션이 없고 기억한 초대가 있으면 링크로 들어왔는지와 관계없이 초대를 남긴 채 hasInvite인 Login이다`() =
        runTest {
            listOf(true, false).forEach { isInviteLinkEntry ->
                arrange(state = SessionState.None, inviteCode = INVITE_CODE)

                assertEquals("link=$isInviteLinkEntry", LOGIN_WITH_INVITE, resolveSplashEntry(isInviteLinkEntry))

                assertTrue("link=$isInviteLinkEntry", IS_REGISTERED !in calls)
                assertEquals("link=$isInviteLinkEntry", INVITE_CODE, pendingInvitationRepository.code)
            }
        }

    @Test
    fun `FR-016 이어받기가 최종 거부되어 세션이 없어져도 기억한 초대가 있으면 hasInvite인 Login이다`() =
        runTest {
            listOf(null, MinoDomainException.Auth(IOException())).forEach { failure ->
                arrange(state = SessionState.LegacyPending, inviteCode = INVITE_CODE)
                sessionRepository.stateAfterResume = SessionState.None
                sessionRepository.resumeFailure = failure

                assertEquals("$failure", LOGIN_WITH_INVITE, resolveSplashEntry(isInviteLinkEntry = true))
            }
        }

    @Test
    fun `FR-016 프로필 확인이 실패했고 세션이 없어졌으면 기억한 초대가 있을 때 hasInvite인 Login이다`() =
        runTest {
            arrange(progress = completedBy(CURRENT_SESSION_ID), inviteCode = INVITE_CODE)
            profileRegistrationRepository.failure = MinoDomainException.Auth(IOException())
            profileRegistrationRepository.onRequest = { sessionRepository.state = SessionState.None }

            assertEquals(LOGIN_WITH_INVITE, resolveSplashEntry(isInviteLinkEntry = true))
        }

    @Test
    fun `TS-024 비회원이 초대 링크로 들어오면 프로필과 온보딩 기록에 관계없이 서버에 묻지 않고 Login이다`() =
        runTest {
            listOf(true, false).forEach { registered ->
                listOf(
                    OnboardingProgress(),
                    stoppedAt(OnboardingStep.TUTORIAL, sessionId = CURRENT_SESSION_ID),
                    completedBy(CURRENT_SESSION_ID),
                ).forEach { progress ->
                    val case = "registered=$registered, $progress"
                    arrange(
                        state = activeSession(SessionType.GUEST),
                        registered = registered,
                        progress = progress,
                        inviteCode = INVITE_CODE,
                    )

                    assertEquals(case, LOGIN_WITH_INVITE, resolveSplashEntry(isInviteLinkEntry = true))

                    assertTrue(case, IS_REGISTERED !in calls)
                    assertEquals(case, progress, onboardingProgressRepository.progress)
                    assertEquals(case, INVITE_CODE, pendingInvitationRepository.code)
                }
            }
        }

    @Test
    fun `FR-015 예전 세션을 이어받아 비회원이 되었고 초대 링크로 들어왔으면 Login이다`() =
        runTest {
            arrange(state = SessionState.LegacyPending, progress = completedBy(null), inviteCode = INVITE_CODE)
            sessionRepository.stateAfterResume = activeSession(SessionType.GUEST)

            assertEquals(LOGIN_WITH_INVITE, resolveSplashEntry(isInviteLinkEntry = true))

            assertTrue(RESUME in calls)
        }

    @Test
    fun `TS-025 프로필이 없는 회원이 초대 링크로 들어오면 초대를 남긴 채 Onboarding이다`() =
        runTest {
            listOf(
                OnboardingProgress(),
                stoppedAt(OnboardingStep.PROFILE, sessionId = CURRENT_SESSION_ID),
                completedBy(CURRENT_SESSION_ID),
            ).forEach { progress ->
                arrange(registered = false, progress = progress, inviteCode = INVITE_CODE)

                assertEquals("$progress", ONBOARDING, resolveSplashEntry(isInviteLinkEntry = true))

                assertEquals("$progress", INVITE_CODE, pendingInvitationRepository.code)
            }
        }

    @Test
    fun `TS-031 프로필이 없는 비회원이 앱 아이콘으로 켜면 초대를 남긴 채 Onboarding이다`() =
        runTest {
            arrange(state = activeSession(SessionType.GUEST), registered = false, inviteCode = INVITE_CODE)

            assertEquals(ONBOARDING, resolveSplashEntry(isInviteLinkEntry = false))

            assertEquals(INVITE_CODE, pendingInvitationRepository.code)
        }

    @Test
    fun `EC-010 TS-037 온보딩을 멈춘 회원이 초대 링크로 들어오면 마친 것으로 적지 않고 fromInviteLink인 Onboarding이다`() =
        runTest {
            OnboardingStep.entries.forEach { step ->
                val progress = stoppedAt(step, sessionId = CURRENT_SESSION_ID)
                arrange(progress = progress, inviteCode = INVITE_CODE)

                assertEquals(
                    "$step",
                    SplashEntry.Onboarding(fromInviteLink = true),
                    resolveSplashEntry(isInviteLinkEntry = true),
                )

                assertEquals("$step", progress, onboardingProgressRepository.progress)
                assertEquals("$step", INVITE_CODE, pendingInvitationRepository.code)
            }
        }

    @Test
    fun `EC-011 온보딩을 멈췄고 앱 아이콘으로 켰으면 초대를 남긴 채 fromInviteLink가 아닌 Onboarding이다`() =
        runTest {
            SessionType.entries.forEach { type ->
                arrange(
                    state = activeSession(type),
                    progress = stoppedAt(OnboardingStep.TUTORIAL, sessionId = CURRENT_SESSION_ID),
                    inviteCode = INVITE_CODE,
                )

                assertEquals("$type", ONBOARDING, resolveSplashEntry(isInviteLinkEntry = false))

                assertEquals("$type", INVITE_CODE, pendingInvitationRepository.code)
            }
        }

    @Test
    fun `TS-026 TS-030 프로필이 있는 회원에게 기억한 초대가 있으면 기록과 초대를 그대로 두고 JoinInvitation이다`() =
        runTest {
            listOf(true, false).forEach { isInviteLinkEntry ->
                listOf(
                    OnboardingProgress(),
                    stoppedAt(OnboardingStep.TUTORIAL, sessionId = PREVIOUS_SESSION_ID),
                    completedBy(CURRENT_SESSION_ID),
                ).forEach { progress ->
                    val case = "link=$isInviteLinkEntry, $progress"
                    arrange(progress = progress, inviteCode = INVITE_CODE)

                    assertEquals(case, JOIN_INVITATION, resolveSplashEntry(isInviteLinkEntry))

                    assertEquals(case, progress, onboardingProgressRepository.progress)
                    assertEquals(case, INVITE_CODE, pendingInvitationRepository.code)
                }
            }
        }

    @Test
    fun `TS-029 프로필 확인이 실패해도 지금 세션으로 마친 회원에게 기억한 초대가 있으면 JoinInvitation이다`() =
        runTest {
            domainFailures().forEach { failure ->
                arrange(progress = completedBy(CURRENT_SESSION_ID), inviteCode = INVITE_CODE)
                profileRegistrationRepository.failure = failure

                assertEquals("$failure", JOIN_INVITATION, resolveSplashEntry(isInviteLinkEntry = true))
            }
        }

    @Test
    fun `FR-010 프로필 확인이 실패했고 마친 기록이 없으면 기억한 초대가 있어도 예외를 그대로 던진다`() =
        runTest {
            val failure = MinoDomainException.Network(IOException())
            arrange(inviteCode = INVITE_CODE)
            profileRegistrationRepository.failure = failure

            assertSame(failure, failureOfResolve())
            assertEquals(INVITE_CODE, pendingInvitationRepository.code)
        }

    @Test
    fun `EC-013 온보딩을 마친 비회원이 앱 아이콘으로 켜면 기억한 초대를 지우고 Main이다`() =
        runTest {
            arrange(
                state = activeSession(SessionType.GUEST),
                progress = completedBy(CURRENT_SESSION_ID),
                inviteCode = INVITE_CODE,
            )

            assertEquals(SplashEntry.Main, resolveSplashEntry(isInviteLinkEntry = false))

            assertNull(pendingInvitationRepository.code)
            assertTrue(MARK_COMPLETED in calls)
        }

    private fun arrange(
        state: SessionState = activeSession(SessionType.MEMBER),
        registered: Boolean = true,
        progress: OnboardingProgress = OnboardingProgress(),
        inviteCode: String? = null,
    ) {
        calls.clear()
        sessionRepository.state = state
        profileRegistrationRepository.registered = registered
        onboardingProgressRepository.progress = progress
        pendingInvitationRepository.code = inviteCode
    }

    private fun activeSession(type: SessionType) = SessionState.Active(type = type, id = CURRENT_SESSION_ID)

    private fun stoppedAt(
        step: OnboardingStep,
        sessionId: String?,
    ) = OnboardingProgress(lastStep = step, isCompleted = false, sessionId = sessionId)

    private fun completedBy(sessionId: String?) =
        OnboardingProgress(
            lastStep = OnboardingStep.TUTORIAL,
            isCompleted = true,
            sessionId = sessionId,
        )

    private fun domainFailures(): List<MinoDomainException> =
        listOf(
            MinoDomainException.Network(IOException()),
            MinoDomainException.Http(code = 500, cause = IOException()),
            MinoDomainException.Auth(IOException()),
        )

    private suspend fun failureOfResolve(): Throwable {
        val entry =
            try {
                resolveSplashEntry(isInviteLinkEntry = false)
            } catch (e: Throwable) {
                return e
            }
        throw AssertionError("예외를 던져야 하는데 $entry 를 돌려줬다")
    }

    /** 스플래시는 세션을 만들거나 끝내지 않는다(SC-007). 이어받기 밖의 변경 함수를 부르면 테스트가 실패한다. */
    private class FakeSessionRepository(
        private val calls: MutableList<String>,
    ) : SessionRepository {
        var state: SessionState = SessionState.None
        var stateAfterResume: SessionState = SessionState.None
        var resumeFailure: Throwable? = null

        override fun observeState(): Flow<SessionState> = flowOf(state)

        override suspend fun currentState(): SessionState = state

        override suspend fun resumeLegacySession() {
            if (state != SessionState.LegacyPending) return
            calls += RESUME
            state = stateAfterResume
            resumeFailure?.let { throw it }
        }

        override suspend fun startGuestSession(): Unit = notExpected()

        override suspend fun login(credential: SocialCredential): Unit = notExpected()

        override suspend fun logout(): Unit = notExpected()

        override suspend fun withdraw(): Unit = notExpected()

        override suspend fun consumeEndReason(): SessionEndReason? = notExpected()
    }

    private class FakeProfileRegistrationRepository(
        private val calls: MutableList<String>,
    ) : ProfileRegistrationRepository {
        var registered: Boolean = false
        var failure: Throwable? = null
        var onRequest: () -> Unit = {}

        override suspend fun isRegistered(): Boolean {
            calls += IS_REGISTERED
            onRequest()
            failure?.let { throw it }
            return registered
        }
    }

    /** 단계와 방은 온보딩이 적는다. 판정이 그 함수를 부르면 테스트가 실패한다. */
    private class FakeOnboardingProgressRepository(
        private val calls: MutableList<String>,
    ) : OnboardingProgressRepository {
        var progress: OnboardingProgress = OnboardingProgress()
        var failure: Throwable? = null

        override suspend fun getProgress(): OnboardingProgress {
            calls += GET_PROGRESS
            failure?.let { throw it }
            return progress
        }

        override suspend fun markCompleted() {
            calls += MARK_COMPLETED
            progress = progress.copy(isCompleted = true, sessionId = CURRENT_SESSION_ID)
        }

        override suspend fun reset() {
            progress = OnboardingProgress()
        }

        override suspend fun setCurrentStep(step: OnboardingStep): Unit = notExpected()

        override suspend fun setCreatedRoomId(roomId: String): Unit = notExpected()

        override suspend fun setInvitedRoomId(roomId: String): Unit = notExpected()
    }

    /** 초대는 판정하기 전에 저장된다. 판정이 새로 기억하면 테스트가 실패한다. */
    private class FakePendingInvitationRepository : PendingInvitationRepository {
        var code: String? = null

        override suspend fun getInviteCode(): String? = code

        override suspend fun remember(inviteCode: String): Unit = notExpected()

        override suspend fun forget(inviteCode: String) {
            if (code == inviteCode) code = null
        }

        override suspend fun clear() {
            code = null
        }
    }

    private companion object {
        const val CURRENT_SESSION_ID = "session-current"
        const val PREVIOUS_SESSION_ID = "session-previous"
        const val INVITE_CODE = "invite-code"

        const val RESUME = "resumeLegacySession"
        const val IS_REGISTERED = "isRegistered"
        const val GET_PROGRESS = "getProgress"
        const val MARK_COMPLETED = "markCompleted"

        val LOGIN = SplashEntry.Login(hasInvite = false)
        val LOGIN_WITH_INVITE = SplashEntry.Login(hasInvite = true)
        val JOIN_INVITATION = SplashEntry.JoinInvitation(inviteCode = INVITE_CODE)
        val ONBOARDING = SplashEntry.Onboarding(fromInviteLink = false)

        fun notExpected(): Nothing = throw AssertionError("진입 판정이 부르지 않는 함수다")
    }
}
