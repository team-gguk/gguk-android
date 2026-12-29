package team.mino.feature.login.main.vm

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.domain.usecase.StartGuestSessionUseCase
import team.mino.core.errorhandling.MinoDomainException
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `둘러보기를 연달아 눌러도 발급은 한 번이고 화면도 한 번만 끝난다`() =
        runTest(testDispatcher) {
            val response = CompletableDeferred<Unit>()
            val repository = FakeSessionRepository { response.await() }
            val viewModel = LoginViewModel(StartGuestSessionUseCase(repository), repository)
            val effects = mutableListOf<LoginSideEffect>()
            backgroundScope.launch { viewModel.sideEffect.toList(effects) }

            viewModel.processIntent(LoginIntent.BrowseClicked)
            viewModel.processIntent(LoginIntent.BrowseClicked)
            response.complete(Unit)

            assertEquals(1, repository.startCount)
            assertEquals(listOf<LoginSideEffect>(LoginSideEffect.Finish), effects)
        }

    @Test
    fun `소셜 로그인 버튼은 세션을 만들지 않고 화면에 머문다`() =
        runTest(testDispatcher) {
            val repository = FakeSessionRepository {}
            val viewModel = LoginViewModel(StartGuestSessionUseCase(repository), repository)
            val effects = mutableListOf<LoginSideEffect>()
            backgroundScope.launch { viewModel.sideEffect.toList(effects) }

            SocialProvider.entries.forEach { viewModel.processIntent(LoginIntent.SocialLoginClicked(it)) }

            assertEquals(0, repository.startCount)
            assertEquals(emptyList<LoginSideEffect>(), effects)
        }

    @Test
    fun `발급에 실패하면 이유를 알리고 닫아도 자동으로 다시 시도하지 않는다`() =
        runTest(testDispatcher) {
            val errors = listOf(
                MinoDomainException.Network(IOException()),
                MinoDomainException.Http(code = 500, cause = IOException()),
                MinoDomainException.Auth(IOException()),
            )
            errors.forEach { error ->
                val repository = FakeSessionRepository { throw error }
                val viewModel = LoginViewModel(StartGuestSessionUseCase(repository), repository)
                val effects = mutableListOf<LoginSideEffect>()
                backgroundScope.launch { viewModel.sideEffect.toList(effects) }

                viewModel.processIntent(LoginIntent.BrowseClicked)
                assertEquals(error, viewModel.state.value.browseError)

                viewModel.processIntent(LoginIntent.BrowseErrorDismissed)
                assertNull(viewModel.state.value.browseError)
                assertEquals(1, repository.startCount)
                assertEquals(emptyList<LoginSideEffect>(), effects)
            }
        }

    @Test
    fun `실패한 뒤 다시 시도하면 대화상자를 닫고 발급을 다시 요청한다`() =
        runTest(testDispatcher) {
            var isConnected = false
            val repository = FakeSessionRepository {
                if (!isConnected) throw MinoDomainException.Network(IOException())
            }
            val viewModel = LoginViewModel(StartGuestSessionUseCase(repository), repository)
            val effects = mutableListOf<LoginSideEffect>()
            backgroundScope.launch { viewModel.sideEffect.toList(effects) }

            viewModel.processIntent(LoginIntent.BrowseClicked)
            isConnected = true
            viewModel.processIntent(LoginIntent.BrowseClicked)

            assertNull(viewModel.state.value.browseError)
            assertEquals(2, repository.startCount)
            assertEquals(listOf<LoginSideEffect>(LoginSideEffect.Finish), effects)
        }

    @Test
    fun `세션이 끝난 이유가 있으면 화면이 다시 붙어도 한 번만 안내한다`() =
        runTest(testDispatcher) {
            SessionEndReason.entries.forEach { reason ->
                val repository = FakeSessionRepository(endReason = reason)
                val viewModel = LoginViewModel(StartGuestSessionUseCase(repository), repository)
                val effects = mutableListOf<LoginSideEffect>()

                // 회전하면 같은 ViewModel에 새 화면이 붙는다.
                repeat(2) {
                    val screen = launch { viewModel.sideEffect.toList(effects) }
                    screen.cancelAndJoin()
                }

                assertEquals(listOf<LoginSideEffect>(LoginSideEffect.ShowSessionEnded(reason)), effects)
                assertEquals(1, repository.consumeCount)
            }
        }

    @Test
    fun `세션이 끝난 이유가 없으면 안내하지 않는다`() =
        runTest(testDispatcher) {
            val repository = FakeSessionRepository()
            val viewModel = LoginViewModel(StartGuestSessionUseCase(repository), repository)
            val effects = mutableListOf<LoginSideEffect>()
            backgroundScope.launch { viewModel.sideEffect.toList(effects) }

            assertEquals(1, repository.consumeCount)
            assertEquals(emptyList<LoginSideEffect>(), effects)
        }

    private class FakeSessionRepository(
        private var endReason: SessionEndReason? = null,
        private val onStart: suspend () -> Unit = {},
    ) : SessionRepository {
        var startCount: Int = 0
            private set

        var consumeCount: Int = 0
            private set

        override suspend fun startGuestSession() {
            startCount++
            onStart()
        }

        override fun observeState(): Flow<SessionState> = error("unused")

        override suspend fun currentState(): SessionState = error("unused")

        override suspend fun resumeLegacySession(): Unit = error("unused")

        override suspend fun login(credential: SocialCredential): Unit = error("unused")

        override suspend fun logout(): Unit = error("unused")

        override suspend fun withdraw(): Unit = error("unused")

        override suspend fun consumeEndReason(): SessionEndReason? {
            consumeCount++
            return endReason.also { endReason = null }
        }
    }
}
