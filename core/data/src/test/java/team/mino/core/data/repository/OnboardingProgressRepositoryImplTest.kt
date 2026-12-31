package team.mino.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import team.mino.core.data.datasource.OnboardingProgressLocalDataSourceImpl
import team.mino.core.domain.model.OnboardingProgress
import team.mino.core.domain.model.OnboardingStep
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.repository.SessionRepository

/**
 * 저장된 원시 값(문자열·불리언)이 [OnboardingProgress]로 조립되는 경계다. 메모리 위의 DataStore에
 * 실제 로컬 저장 구현을 얹어, 세션 ID가 다른 값과 **한 번의 저장으로** 적히는지까지 본다.
 *
 * 계약은 `docs/specs/onboarding-flow/contracts/onboarding-progress.md` §2, 키별 기본값은
 * `docs/specs/onboarding-flow/data-model.md` §4.1이 소유한다. 세션 ID의 계약은
 * `docs/specs/splash-screen/contracts/invitation-acceptance.md` §3이 소유한다.
 */
class OnboardingProgressRepositoryImplTest {
    private val dataStore = InMemoryPreferencesDataStore()
    private val sessionRepository = FakeSessionRepository(activeSession("session-1"))
    private val repository =
        OnboardingProgressRepositoryImpl(OnboardingProgressLocalDataSourceImpl(dataStore), sessionRepository)

    /** 쓰기 함수 넷. 세션 ID의 규칙은 넷에 똑같이 걸린다. */
    private val writes: Map<String, suspend () -> Unit> =
        mapOf(
            "setCurrentStep" to { repository.setCurrentStep(OnboardingStep.INVITE) },
            "setCreatedRoomId" to { repository.setCreatedRoomId("room-1") },
            "setInvitedRoomId" to { repository.setInvitedRoomId("room-9") },
            "markCompleted" to { repository.markCompleted() },
        )

    /** 키가 하나도 저장된 적 없는 첫 설치. 모든 필드가 모델의 기본값이다(data-model §4.1). */
    @Test
    fun `저장된 값이 없으면 기본값을 돌려준다`() =
        runTest {
            val progress = repository.getProgress()

            assertEquals(OnboardingStep.PROFILE, progress.lastStep)
            assertNull(progress.createdRoomId)
            assertFalse(progress.isCompleted)
            assertNull(progress.sessionId)
            assertEquals(OnboardingProgress(), progress)
        }

    /** 저장 포맷이 `OnboardingStep.name`이라는 것까지 고정한다 — 이 문자열이 다음 실행의 입력이다. */
    @Test
    fun `기록한 스텝을 이름으로 저장하고 그대로 되읽는다`() =
        runTest {
            repository.setCurrentStep(OnboardingStep.ROOM_FORM)

            assertEquals("ROOM_FORM", dataStore.preferences[LAST_STEP_KEY])
            assertEquals(OnboardingStep.ROOM_FORM, repository.getProgress().lastStep)
        }

    /** 어느 스텝에서 중단해도 그 스텝으로 재개해야 하므로 네 값 전부가 왕복해야 한다. */
    @Test
    fun `모든 스텝이 왕복한다`() =
        runTest {
            OnboardingStep.entries.forEach { step ->
                repository.setCurrentStep(step)

                assertEquals(step, repository.getProgress().lastStep)
            }
        }

    @Test
    fun `기록한 공동방 id를 그대로 되읽는다`() =
        runTest {
            repository.setCreatedRoomId("room-1")

            assertEquals("room-1", repository.getProgress().createdRoomId)
        }

    @Test
    fun `기록한 초대 참여 방 id를 그대로 되읽는다`() =
        runTest {
            repository.setInvitedRoomId("room-9")

            assertEquals("room-9", repository.getProgress().invitedRoomId)
        }

    @Test
    fun `완료를 기록하면 완료로 읽힌다`() =
        runTest {
            assertFalse("사전 조건: 완료 표시가 서 있지 않다", repository.getProgress().isCompleted)

            repository.markCompleted()

            assertTrue(repository.getProgress().isCompleted)
        }

    /** 네 쓰기는 서로 다른 키다. 하나를 쓴다고 나머지가 덮이면 재개 지점이나 방 id를 잃는다. */
    @Test
    fun `네 쓰기가 서로를 덮지 않는다`() =
        runTest {
            repository.setCurrentStep(OnboardingStep.INVITE)
            repository.setCreatedRoomId("room-1")
            repository.setInvitedRoomId("room-9")
            repository.markCompleted()

            assertEquals(
                OnboardingProgress(
                    lastStep = OnboardingStep.INVITE,
                    createdRoomId = "room-1",
                    invitedRoomId = "room-9",
                    isCompleted = true,
                    sessionId = "session-1",
                ),
                repository.getProgress(),
            )
        }

    @Test
    fun `지우면 세션 ID까지 모든 값이 기본값으로 돌아간다`() =
        runTest {
            repository.setCurrentStep(OnboardingStep.TUTORIAL)
            repository.setCreatedRoomId("room-1")
            repository.setInvitedRoomId("room-9")
            repository.markCompleted()

            repository.reset()

            assertEquals(OnboardingProgress(), repository.getProgress())
            assertEquals(emptyPreferences(), dataStore.preferences)
        }

    @Test
    fun `FR-011 FR-013 쓰기 함수 넷이 지금 세션의 ID를 한 번의 저장으로 함께 적는다`() =
        runTest {
            writes.forEach { (name, write) ->
                repository.reset()
                val updatesBefore = dataStore.updateCount

                write()

                assertEquals(name, "session-1", repository.getProgress().sessionId)
                assertEquals(name, "session-1", dataStore.preferences[SESSION_ID_KEY])
                assertEquals("$name: 나눠 적으면 그 사이에 앱이 꺼질 수 있다", 1, dataStore.updateCount - updatesBefore)
            }
        }

    @Test
    fun `FR-011 FR-013 세션이 바뀐 뒤에 적으면 쓰기 함수 넷 모두 새 세션의 ID로 바꾼다`() =
        runTest {
            writes.forEach { (name, write) ->
                sessionRepository.state = activeSession("session-1")
                repository.setCurrentStep(OnboardingStep.PROFILE)
                sessionRepository.state = activeSession("session-2")

                write()

                assertEquals(name, "session-2", repository.getProgress().sessionId)
            }
        }

    /** 읽는 쪽이 지금 세션과 견줘야 하므로, 읽을 때 지금 세션의 ID로 채우거나 지우지 않는다. */
    @Test
    fun `FR-011 세션이 바뀌어도 읽을 때는 적을 때의 세션 ID를 돌려준다`() =
        runTest {
            repository.markCompleted()

            listOf(activeSession("session-2"), SessionState.LegacyPending, SessionState.None).forEach { state ->
                sessionRepository.state = state

                assertEquals(
                    "$state",
                    OnboardingProgress(isCompleted = true, sessionId = "session-1"),
                    repository.getProgress(),
                )
            }
        }

    @Test
    fun `로그인 도입 전의 기록은 세션 ID만 null이고 나머지 값은 유지된다`() =
        runTest {
            dataStore.edit { preferences ->
                preferences[LAST_STEP_KEY] = "TUTORIAL"
                preferences[CREATED_ROOM_ID_KEY] = "room-1"
                preferences[COMPLETED_KEY] = true
            }

            assertEquals(
                OnboardingProgress(
                    lastStep = OnboardingStep.TUTORIAL,
                    createdRoomId = "room-1",
                    isCompleted = true,
                    sessionId = null,
                ),
                repository.getProgress(),
            )
        }

    /** 세션 ID 없이 적으면 로그인 도입 전의 기록으로 읽힌다. */
    @Test
    fun `세션이 Active가 아니면 쓰기 함수 넷 모두 아무것도 적지 않는다`() =
        runTest {
            inactiveStates.forEach { state ->
                sessionRepository.state = state

                writes.forEach { (name, write) ->
                    write()

                    assertEquals("$state $name", emptyPreferences(), dataStore.preferences)
                }
            }
        }

    @Test
    fun `세션이 Active가 아니면 이미 있는 기록도 바꾸지 않는다`() =
        runTest {
            repository.setCurrentStep(OnboardingStep.ROOM_FORM)
            val recorded = dataStore.preferences

            inactiveStates.forEach { state ->
                sessionRepository.state = state

                writes.forEach { (name, write) ->
                    write()

                    assertEquals("$state $name", recorded, dataStore.preferences)
                }
            }
        }

    @Test
    fun `세션이 Active가 아니어도 지우기는 모든 값을 지운다`() =
        runTest {
            inactiveStates.forEach { state ->
                sessionRepository.state = activeSession("session-1")
                writes.values.forEach { write -> write() }
                sessionRepository.state = state

                repository.reset()

                assertEquals("$state", emptyPreferences(), dataStore.preferences)
            }
        }

    /**
     * 낡거나 손상된 값이다. 던지지 않고 [OnboardingStep.PROFILE]로 떨어뜨린다 — 온보딩을 처음부터
     * 태우는 편이 홈으로 튕기는 것보다 안전하다(계약 §2 · SC-002).
     */
    @Test
    fun `알 수 없는 스텝 이름은 던지지 않고 PROFILE로 떨어진다`() =
        runTest {
            dataStore.edit { preferences ->
                preferences[LAST_STEP_KEY] = "GARDEN"
                preferences[CREATED_ROOM_ID_KEY] = "room-1"
            }

            val progress = repository.getProgress()

            assertEquals(OnboardingStep.PROFILE, progress.lastStep)
            assertEquals("스텝만 떨어질 뿐 나머지 값은 유지된다", "room-1", progress.createdRoomId)
        }

    /** 빈 문자열도 어느 스텝 이름과도 맞지 않는다. 같은 폴백을 탄다. */
    @Test
    fun `빈 스텝 이름도 PROFILE로 떨어진다`() =
        runTest {
            dataStore.edit { preferences -> preferences[LAST_STEP_KEY] = "" }

            assertEquals(OnboardingStep.PROFILE, repository.getProgress().lastStep)
        }

    /** 대소문자가 다른 값은 다른 값이다. 관대하게 해석하면 손상된 값을 정상으로 오인한다. */
    @Test
    fun `대소문자가 다른 스텝 이름은 PROFILE로 떨어진다`() =
        runTest {
            dataStore.edit { preferences ->
                preferences[LAST_STEP_KEY] = "invite"
                preferences[CREATED_ROOM_ID_KEY] = "room-1"
            }

            assertEquals(OnboardingStep.PROFILE, repository.getProgress().lastStep)
        }

    private companion object {
        val LAST_STEP_KEY = stringPreferencesKey("onboarding_last_step")
        val CREATED_ROOM_ID_KEY = stringPreferencesKey("onboarding_created_room_id")
        val COMPLETED_KEY = booleanPreferencesKey("onboarding_completed")
        val SESSION_ID_KEY = stringPreferencesKey("onboarding_session_id")

        val inactiveStates = listOf(SessionState.None, SessionState.LegacyPending)

        fun activeSession(id: String) = SessionState.Active(type = SessionType.MEMBER, id = id)
    }
}

/** 메모리에만 보관하는 DataStore. 저장이 몇 번 일어났는지 [updateCount]로 센다. */
private class InMemoryPreferencesDataStore : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())

    val preferences: Preferences get() = state.value
    var updateCount = 0
        private set

    override val data: Flow<Preferences> = state

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        val updated = transform(state.value)
        updateCount++
        state.value = updated
        return updated
    }
}

/** 지금 세션의 상태만 답한다. 온보딩 기록은 세션을 만들거나 바꾸지 않으므로 나머지는 부르면 실패한다. */
private class FakeSessionRepository(
    initial: SessionState,
) : SessionRepository {
    private val sessionState = MutableStateFlow(initial)

    var state: SessionState by sessionState::value

    override fun observeState(): Flow<SessionState> = sessionState

    override suspend fun currentState(): SessionState = state

    override suspend fun startGuestSession() = unexpected()

    override suspend fun resumeLegacySession() = unexpected()

    override suspend fun login(credential: SocialCredential) = unexpected()

    override suspend fun logout() = unexpected()

    override suspend fun withdraw() = unexpected()

    override suspend fun consumeEndReason(): SessionEndReason? = unexpected()

    private fun unexpected(): Nothing = error("온보딩 기록이 부르지 않아야 할 함수다")
}
