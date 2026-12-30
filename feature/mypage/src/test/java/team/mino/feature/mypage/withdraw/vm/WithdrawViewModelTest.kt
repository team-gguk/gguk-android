package team.mino.feature.mypage.withdraw.vm

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.domain.usecase.WithdrawUseCase
import team.mino.core.errorhandling.MinoDomainException
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class WithdrawViewModelTest {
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
    fun `TS-010 확인을 체크하지 않았거나 체크를 풀었으면 탈퇴하지 않는다`() {
        val sessionRepository = FakeSessionRepository()
        val viewModel = createViewModel(sessionRepository)

        viewModel.processIntent(WithdrawIntent.OnWithdrawClick)

        viewModel.processIntent(WithdrawIntent.OnAgreementClick)
        viewModel.processIntent(WithdrawIntent.OnAgreementClick)
        viewModel.processIntent(WithdrawIntent.OnWithdrawClick)

        assertFalse(viewModel.state.value.isAgreed)
        assertEquals(0, sessionRepository.withdrawCount)
    }

    @Test
    fun `TS-009 체크하고 누르면 바로 한 번 탈퇴하고 화면 이동이나 실패 안내를 내보내지 않는다`() =
        runTest(testDispatcher) {
            val sessionRepository = FakeSessionRepository()
            val viewModel = createViewModel(sessionRepository)
            val effects = collectEffects(viewModel)
            val domainErrors = collectDomainErrors(viewModel)

            viewModel.agreeAndWithdraw()

            assertEquals(1, sessionRepository.withdrawCount)
            assertEquals(emptyList<WithdrawSideEffect>(), effects)
            assertEquals(emptyList<MinoDomainException>(), domainErrors)
        }

    @Test
    fun `TS-017 뒤로 가면 탈퇴하지 않고 돌아간다`() =
        runTest(testDispatcher) {
            val sessionRepository = FakeSessionRepository()
            val viewModel = createViewModel(sessionRepository)
            val effects = collectEffects(viewModel)

            viewModel.processIntent(WithdrawIntent.OnAgreementClick)
            viewModel.processIntent(WithdrawIntent.OnBackClick)

            assertEquals(listOf<WithdrawSideEffect>(WithdrawSideEffect.NavigateBack), effects)
            assertEquals(0, sessionRepository.withdrawCount)
        }

    @Test
    fun `TS-016 EC-006 탈퇴에 실패하면 화면에 머물며 알리고 체크를 유지해 바로 다시 시도한다`() =
        runTest(testDispatcher) {
            val sessionRepository = FakeSessionRepository { throw NETWORK_ERROR }
            val viewModel = createViewModel(sessionRepository)
            val effects = collectEffects(viewModel)
            val domainErrors = collectDomainErrors(viewModel)

            viewModel.agreeAndWithdraw()
            assertEquals(listOf<MinoDomainException>(NETWORK_ERROR), domainErrors)
            assertEquals(emptyList<WithdrawSideEffect>(), effects)
            assertTrue(viewModel.state.value.isAgreed)

            viewModel.processIntent(WithdrawIntent.OnWithdrawClick)
            assertEquals(2, sessionRepository.withdrawCount)
        }

    @Test
    fun `EC-009 처리하는 동안 다시 누르거나 뒤로 가도 한 번만 처리하고 화면을 벗어나지 않는다`() =
        runTest(testDispatcher) {
            val response = CompletableDeferred<Unit>()
            val sessionRepository = FakeSessionRepository { response.await() }
            val viewModel = createViewModel(sessionRepository)
            val effects = collectEffects(viewModel)

            viewModel.agreeAndWithdraw()
            viewModel.processIntent(WithdrawIntent.OnWithdrawClick)
            viewModel.processIntent(WithdrawIntent.OnBackClick)
            response.complete(Unit)

            assertEquals(1, sessionRepository.withdrawCount)
            assertEquals(emptyList<WithdrawSideEffect>(), effects)
        }

    @Test
    fun `UX-003 탈퇴가 1초를 넘으면 진행을 보이고 실패하면 거둔다`() =
        runTest(testDispatcher) {
            val response = CompletableDeferred<Unit>()
            val viewModel = createViewModel(FakeSessionRepository { response.await() })

            viewModel.agreeAndWithdraw()
            advanceTimeBy(PROGRESS_DELAY_MILLIS - 1)
            assertFalse(viewModel.state.value.isProgressVisible)

            advanceTimeBy(2)
            assertTrue(viewModel.state.value.isProgressVisible)

            response.completeExceptionally(NETWORK_ERROR)
            assertFalse(viewModel.state.value.isProgressVisible)
        }

    private fun createViewModel(sessionRepository: SessionRepository) =
        WithdrawViewModel(withdraw = WithdrawUseCase(sessionRepository))

    private fun WithdrawViewModel.agreeAndWithdraw() {
        processIntent(WithdrawIntent.OnAgreementClick)
        processIntent(WithdrawIntent.OnWithdrawClick)
    }

    private fun TestScope.collectEffects(viewModel: WithdrawViewModel): List<WithdrawSideEffect> {
        val effects = mutableListOf<WithdrawSideEffect>()
        backgroundScope.launch { viewModel.sideEffect.toList(effects) }
        return effects
    }

    private fun TestScope.collectDomainErrors(viewModel: WithdrawViewModel): List<MinoDomainException> {
        val errors = mutableListOf<MinoDomainException>()
        backgroundScope.launch { viewModel.domainErrors.toList(errors) }
        return errors
    }

    private class FakeSessionRepository(
        private val onWithdraw: suspend () -> Unit = {},
    ) : SessionRepository {
        var withdrawCount: Int = 0
            private set

        override suspend fun withdraw() {
            withdrawCount++
            onWithdraw()
        }

        override fun observeState(): Flow<SessionState> = error("unused")

        override suspend fun currentState(): SessionState = error("unused")

        override suspend fun startGuestSession(): Unit = error("unused")

        override suspend fun resumeLegacySession(): Unit = error("unused")

        override suspend fun login(credential: SocialCredential): Unit = error("unused")

        override suspend fun logout(): Unit = error("unused")

        override suspend fun consumeEndReason(): SessionEndReason? = error("unused")
    }

    private companion object {
        const val PROGRESS_DELAY_MILLIS = 1_000L
        val NETWORK_ERROR = MinoDomainException.Network(IOException())
    }
}
