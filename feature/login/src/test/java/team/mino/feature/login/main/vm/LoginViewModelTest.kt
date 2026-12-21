package team.mino.feature.login.main.vm

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.domain.model.AnonymousSession
import team.mino.core.domain.repository.AnonymousAuthRepository
import team.mino.core.domain.usecase.EnsureAnonymousSessionUseCase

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

    /** 응답을 기다리는 동안 다른 버튼을 눌러도 세션 확보는 한 번만 나가고, 끝나면 화면도 한 번만 닫힌다. */
    @Test
    fun `세션 확보를 기다리는 동안 온 탭은 무시한다`() =
        runTest(testDispatcher) {
            val response = CompletableDeferred<AnonymousSession>()
            val repository = FakeAnonymousAuthRepository { response.await() }
            val viewModel = LoginViewModel(EnsureAnonymousSessionUseCase(repository))
            val effects = mutableListOf<LoginSideEffect>()
            backgroundScope.launch { viewModel.sideEffect.toList(effects) }

            viewModel.processIntent(LoginIntent.SocialLoginClicked(SocialProvider.entries.first()))
            viewModel.processIntent(LoginIntent.BrowseClicked)
            response.complete(AnonymousSession("anonymous-user"))

            assertEquals(1, repository.callCount)
            assertEquals(listOf<LoginSideEffect>(LoginSideEffect.Finish), effects)
        }

    private class FakeAnonymousAuthRepository(
        private val session: suspend () -> AnonymousSession,
    ) : AnonymousAuthRepository {
        var callCount: Int = 0
            private set

        override suspend fun ensureSession(): AnonymousSession {
            callCount++
            return session()
        }

        override suspend fun currentSession(): AnonymousSession? = null
    }
}
