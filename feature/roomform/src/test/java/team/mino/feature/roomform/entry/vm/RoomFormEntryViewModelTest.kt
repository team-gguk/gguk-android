package team.mino.feature.roomform.entry.vm

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.navigation.activity.launcher.EXTRA_ROOM_FORM_ONBOARDING
import team.mino.core.navigation.activity.launcher.EXTRA_ROOM_FORM_ROOM_ID
import team.mino.feature.roomform.entry.model.LoginNotice
import team.mino.feature.roomform.fake.FakeSessionRepository
import team.mino.feature.roomform.form.vm.RoomFormOutcome

/** 폼보다 먼저 로그인을 묻는 판정(room-form-ui.md §1). */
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

    @Test
    fun `쓸 수 있는 세션이 없어도 로그인을 연다`() =
        runTest {
            listOf(SessionState.None, SessionState.LegacyPending).forEach { sessionState ->
                val viewModel = createViewModel(sessionState)

                assertFalse(viewModel.state.value.isFormVisible)
                assertEquals(listOf(RoomFormEntrySideEffect.OpenLogin), collectSideEffects(viewModel))
            }
        }

    @Test
    fun `온보딩의 회원은 폼이 열린다`() =
        runTest {
            val viewModel =
                createViewModel(SessionType.MEMBER, SavedStateHandle(mapOf(EXTRA_ROOM_FORM_ONBOARDING to true)))

            assertTrue(viewModel.state.value.isFormVisible)
            assertTrue(collectSideEffects(viewModel).isEmpty())
        }

    @Test
    fun `이미 쓰던 계정으로 로그인해도 폼이 열린다`() =
        runTest {
            val viewModel = createViewModel(SessionType.GUEST)
            val notice = LoginNotice(SocialProvider.Google, LoginAccountKind.EXISTING)

            viewModel.processIntent(RoomFormEntryIntent.LoginOpened)
            viewModel.processIntent(RoomFormEntryIntent.LoggedIn(notice))

            assertEquals(RoomFormEntryUiState(isFormVisible = true, loginNotice = notice), viewModel.state.value)
        }

    @Test
    fun `폼을 연 뒤 다시 만들어지면 세션과 상관없이 폼이 열린다`() =
        runTest {
            val handle = SavedStateHandle()
            createViewModel(SessionType.GUEST, handle).apply {
                processIntent(RoomFormEntryIntent.LoginOpened)
                processIntent(RoomFormEntryIntent.LoggedIn(notice = null))
            }

            val restored = createViewModel(SessionType.GUEST, handle)

            assertTrue(restored.state.value.isFormVisible)
            assertTrue(collectSideEffects(restored).isEmpty())
        }

    private fun createViewModel(
        sessionType: SessionType,
        handle: SavedStateHandle = SavedStateHandle(),
    ) = createViewModel(SessionState.Active(type = sessionType, id = "session-1"), handle)

    private fun createViewModel(
        sessionState: SessionState,
        handle: SavedStateHandle = SavedStateHandle(),
    ) = RoomFormEntryViewModel(handle, FakeSessionRepository(sessionState))

    private fun TestScope.collectSideEffects(viewModel: RoomFormEntryViewModel): List<RoomFormEntrySideEffect> {
        val collected = mutableListOf<RoomFormEntrySideEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.sideEffect.toList(collected) }
        return collected
    }
}
