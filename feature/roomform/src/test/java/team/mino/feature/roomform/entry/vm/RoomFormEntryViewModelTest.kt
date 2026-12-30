package team.mino.feature.roomform.entry.vm

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.domain.model.LoginAccountKind
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.navigation.activity.launcher.EXTRA_ROOM_FORM_ONBOARDING
import team.mino.core.navigation.activity.launcher.EXTRA_ROOM_FORM_ROOM_ID
import team.mino.feature.roomform.entry.model.LoginNotice
import team.mino.feature.roomform.form.vm.RoomFormOutcome

/** 폼보다 먼저 로그인을 묻는 판정(login spec FR-014, research.md R-004). */
@OptIn(ExperimentalCoroutinesApi::class)
class RoomFormEntryViewModelTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `회원은 로그인 없이 폼이 열린다`() =
        runTest {
            val viewModel = createViewModel(SessionType.MEMBER)

            assertTrue(viewModel.state.value.isFormVisible)
            assertTrue(collectSideEffects(viewModel).isEmpty())
        }

    @Test
    fun `비회원이 새 방을 만들려 하면 폼 대신 로그인을 연다`() =
        runTest {
            val viewModel = createViewModel(SessionType.GUEST)

            assertFalse(viewModel.state.value.isFormVisible)
            assertEquals(listOf(RoomFormEntrySideEffect.OpenLogin), collectSideEffects(viewModel))
        }

    @Test
    fun `방 편집은 비회원에게도 로그인을 묻지 않는다`() =
        runTest {
            val viewModel =
                createViewModel(SessionType.GUEST, SavedStateHandle(mapOf(EXTRA_ROOM_FORM_ROOM_ID to "room-1")))

            assertTrue(viewModel.state.value.isFormVisible)
            assertTrue(collectSideEffects(viewModel).isEmpty())
        }

    @Test
    fun `온보딩의 비회원은 로그인 없이 건너뛴다`() =
        runTest {
            val viewModel =
                createViewModel(SessionType.GUEST, SavedStateHandle(mapOf(EXTRA_ROOM_FORM_ONBOARDING to true)))

            assertFalse(viewModel.state.value.isFormVisible)
            assertEquals(
                listOf(RoomFormEntrySideEffect.Finish(RoomFormOutcome.Skipped)),
                collectSideEffects(viewModel),
            )
        }

    @Test
    fun `로그인하면 폼이 열리고 안내가 남는다`() =
        runTest {
            val viewModel = createViewModel(SessionType.GUEST)
            val notice = LoginNotice(SocialProvider.Kakao, LoginAccountKind.NEW)

            viewModel.processIntent(RoomFormEntryIntent.LoginOpened)
            viewModel.processIntent(RoomFormEntryIntent.LoggedIn(notice))

            assertEquals(RoomFormEntryUiState(isFormVisible = true, loginNotice = notice), viewModel.state.value)
        }

    @Test
    fun `로그인을 취소하면 폼을 열지 않고 취소로 끝낸다`() =
        runTest {
            val viewModel = createViewModel(SessionType.GUEST)
            val sideEffects = collectSideEffects(viewModel)

            viewModel.processIntent(RoomFormEntryIntent.LoginOpened)
            viewModel.processIntent(RoomFormEntryIntent.LoginCanceled)

            assertFalse(viewModel.state.value.isFormVisible)
            assertEquals(RoomFormEntrySideEffect.Finish(RoomFormOutcome.Cancelled), sideEffects.last())
        }

    @Test
    fun `로그인을 연 뒤 다시 만들어져도 로그인을 또 열지 않는다`() =
        runTest {
            val handle = SavedStateHandle()
            createViewModel(SessionType.GUEST, handle).processIntent(RoomFormEntryIntent.LoginOpened)

            val restored = createViewModel(SessionType.GUEST, handle)

            assertFalse(restored.state.value.isFormVisible)
            assertTrue(collectSideEffects(restored).isEmpty())
        }

    private fun createViewModel(
        sessionType: SessionType,
        handle: SavedStateHandle = SavedStateHandle(),
    ) = RoomFormEntryViewModel(handle, FakeSessionRepository(sessionType))

    private fun TestScope.collectSideEffects(viewModel: RoomFormEntryViewModel): List<RoomFormEntrySideEffect> {
        val collected = mutableListOf<RoomFormEntrySideEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.sideEffect.toList(collected) }
        return collected
    }

    /** 진입 판정은 세션을 읽기만 한다. 나머지를 부르면 실패한다. */
    private class FakeSessionRepository(
        private val type: SessionType,
    ) : SessionRepository {
        override suspend fun currentState(): SessionState = SessionState.Active(type = type, id = "session-1")

        override fun observeState(): Flow<SessionState> = error("unused")

        override suspend fun startGuestSession(): Unit = error("unused")

        override suspend fun resumeLegacySession(): Unit = error("unused")

        override suspend fun login(credential: SocialCredential): Unit = error("unused")

        override suspend fun logout(): Unit = error("unused")

        override suspend fun withdraw(): Unit = error("unused")

        override suspend fun consumeEndReason(): SessionEndReason? = error("unused")
    }
}
