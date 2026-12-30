package team.mino.feature.mypage.account.vm

import android.app.Activity
import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.domain.model.LinkLoginMethodResult
import team.mino.core.domain.model.LoginMethod
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.repository.AccountRepository
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.domain.usecase.LogoutUseCase
import team.mino.core.errorhandling.DomainErrorEmitter
import team.mino.core.errorhandling.MinoDomainException
import team.mino.core.navigation.activity.launcher.LoginLauncher
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {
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
    fun `TS-001 연결된 수단을 서버가 준 순서대로 모두 보인다`() {
        val state = createViewModel(FakeAccountRepository(listOf(LoginMethod.GOOGLE, LoginMethod.KAKAO))).state.value

        assertEquals(listOf(LoginMethod.GOOGLE, LoginMethod.KAKAO), state.loginMethods)
        assertNull(state.loadError)
    }

    @Test
    fun `EC-003 이 앱에서 연결할 수 없는 애플도 연결돼 있으면 보인다`() {
        val state = createViewModel(FakeAccountRepository(listOf(LoginMethod.APPLE, LoginMethod.KAKAO))).state.value

        assertEquals(listOf(LoginMethod.APPLE, LoginMethod.KAKAO), state.loginMethods)
    }

    @Test
    fun `FR-001 화면이 다시 보이면 수단을 다시 읽는다`() {
        val accountRepository = FakeAccountRepository(listOf(LoginMethod.KAKAO))
        val viewModel = createViewModel(accountRepository)

        accountRepository.methods = listOf(LoginMethod.KAKAO, LoginMethod.APPLE)
        viewModel.processIntent(AccountIntent.OnScreenResumed)

        assertEquals(listOf(LoginMethod.KAKAO, LoginMethod.APPLE), viewModel.state.value.loginMethods)
    }

    @Test
    fun `FR-001 수단을 읽지 못하면 실패를 보이고 다시 시도하면 목록을 채운다`() {
        val accountRepository = FakeAccountRepository(failure = NETWORK_ERROR)
        val viewModel = createViewModel(accountRepository)
        assertEquals(NETWORK_ERROR, viewModel.state.value.loadError)

        accountRepository.failure = null
        viewModel.processIntent(AccountIntent.OnRetryClick)

        assertNull(viewModel.state.value.loadError)
        assertEquals(listOf(LoginMethod.KAKAO), viewModel.state.value.loginMethods)
    }

    @Test
    fun `TS-020 EC-010 이 앱에서 연결할 수 있고 아직 연결하지 않은 수단만 추가할 수 있다`() {
        val expected = mapOf(
            listOf(LoginMethod.KAKAO) to listOf(SocialProvider.Google),
            listOf(LoginMethod.GOOGLE, LoginMethod.APPLE) to listOf(SocialProvider.Kakao),
            listOf(LoginMethod.APPLE) to listOf(SocialProvider.Kakao, SocialProvider.Google),
            listOf(LoginMethod.KAKAO, LoginMethod.GOOGLE) to emptyList<SocialProvider>(),
        )
        expected.forEach { (methods, addable) ->
            assertEquals(addable, createViewModel(FakeAccountRepository(methods)).state.value.addableProviders)
        }
    }

    @Test
    fun `FR-015 로그인 방법 추가를 누르면 추가할 수 있는 수단을 실어 추가 창을 연다`() =
        runTest(testDispatcher) {
            val viewModel = createViewModel(FakeAccountRepository(listOf(LoginMethod.KAKAO)))
            val effects = collectEffects(viewModel)

            viewModel.processIntent(AccountIntent.OnAddMethodClick)

            assertEquals(
                listOf<AccountSideEffect>(AccountSideEffect.NavigateToAddMethod(listOf(SocialProvider.Google))),
                effects,
            )
        }

    @Test
    fun `TS-018 수단을 연결하고 돌아오면 목록에 더해지고 추가했다고 알린다`() =
        runTest(testDispatcher) {
            val accountRepository = FakeAccountRepository(listOf(LoginMethod.KAKAO))
            val viewModel = createViewModel(accountRepository)
            val effects = collectEffects(viewModel)

            accountRepository.methods = listOf(LoginMethod.KAKAO, LoginMethod.GOOGLE)
            viewModel.returnFromAddMethod(SocialProvider.Google)

            assertEquals(listOf(LoginMethod.KAKAO, LoginMethod.GOOGLE), viewModel.state.value.loginMethods)
            assertEquals(
                listOf<AccountSideEffect>(AccountSideEffect.ShowMethodAdded(SocialProvider.Google)),
                effects,
            )
        }

    @Test
    fun `R-003 이미 연결돼 있던 수단이면 알리지 않고 목록만 맞춘다`() =
        runTest(testDispatcher) {
            val accountRepository = FakeAccountRepository(listOf(LoginMethod.KAKAO))
            val viewModel = createViewModel(accountRepository)
            val effects = collectEffects(viewModel)

            accountRepository.methods = listOf(LoginMethod.KAKAO, LoginMethod.GOOGLE)
            viewModel.returnFromAddMethod(provider = null)

            assertEquals(listOf(LoginMethod.KAKAO, LoginMethod.GOOGLE), viewModel.state.value.loginMethods)
            assertEquals(emptyList<AccountSideEffect>(), effects)
        }

    @Test
    fun `TS-021 EC-012 해제를 확인하면 그 수단만 끊고 목록에서 뺀다`() {
        LINKED_BOTH.forEach { method ->
            val accountRepository = FakeAccountRepository(LINKED_BOTH)
            val sessionRepository = FakeSessionRepository()
            val viewModel = createViewModel(accountRepository, sessionRepository)

            viewModel.processIntent(AccountIntent.OnUnlinkClick(method))
            assertEquals(AccountDialog.Unlink(method), viewModel.state.value.dialog)
            assertEquals(emptyList<LoginMethod>(), accountRepository.unlinkRequests)
            viewModel.processIntent(AccountIntent.OnDialogConfirmed)

            assertEquals(listOf(method), accountRepository.unlinkRequests)
            assertEquals(LINKED_BOTH - method, viewModel.state.value.loginMethods)
            assertNull(viewModel.state.value.dialog)
            assertEquals(0, sessionRepository.logoutCount)
        }
    }

    @Test
    fun `EC-011 다른 수단이 남아 있으면 애플도 해제할 수 있다`() {
        val accountRepository = FakeAccountRepository(listOf(LoginMethod.APPLE, LoginMethod.KAKAO))
        val viewModel = createViewModel(accountRepository)

        viewModel.confirmUnlink(LoginMethod.APPLE)

        assertEquals(listOf(LoginMethod.APPLE), accountRepository.unlinkRequests)
        assertEquals(listOf(LoginMethod.KAKAO), viewModel.state.value.loginMethods)
    }

    @Test
    fun `FR-016 해제 확인을 취소하면 대화상자만 닫는다`() {
        val accountRepository = FakeAccountRepository(LINKED_BOTH)
        val viewModel = createViewModel(accountRepository)

        viewModel.processIntent(AccountIntent.OnUnlinkClick(LoginMethod.GOOGLE))
        viewModel.processIntent(AccountIntent.OnDialogDismissed)

        assertNull(viewModel.state.value.dialog)
        assertEquals(emptyList<LoginMethod>(), accountRepository.unlinkRequests)
        assertEquals(LINKED_BOTH, viewModel.state.value.loginMethods)
    }

    @Test
    fun `TS-022 FR-017 마지막 남은 수단은 해제할 수 없다`() {
        LoginMethod.entries.forEach { method ->
            val accountRepository = FakeAccountRepository(listOf(method))
            val viewModel = createViewModel(accountRepository)
            assertFalse(viewModel.state.value.canUnlink)

            viewModel.confirmUnlink(method)

            assertNull(viewModel.state.value.dialog)
            assertEquals(emptyList<LoginMethod>(), accountRepository.unlinkRequests)
        }
    }

    @Test
    fun `EC-013 다른 기기에서 먼저 해제해 하나만 남았으면 실패를 알리고 목록을 지금 상태로 고친다`() =
        runTest(testDispatcher) {
            val error = MinoDomainException.Http(code = 409, cause = IOException())
            val accountRepository = FakeAccountRepository(LINKED_BOTH, onUnlink = { throw error })
            val viewModel = createViewModel(accountRepository)
            val unlinkErrors = collectDomainErrors(viewModel.unlinkErrors)

            accountRepository.methods = listOf(LoginMethod.KAKAO)
            viewModel.confirmUnlink(LoginMethod.KAKAO)

            assertEquals(listOf(LoginMethod.KAKAO), viewModel.state.value.loginMethods)
            assertFalse(viewModel.state.value.canUnlink)
            assertNull(viewModel.state.value.dialog)
            assertEquals(listOf<MinoDomainException>(error), unlinkErrors)
        }

    @Test
    fun `FR-018 UX-002 해제에 실패하면 목록을 그대로 두고 로그아웃 실패와 구분해 알리며 다시 시도할 수 있다`() =
        runTest(testDispatcher) {
            val accountRepository = FakeAccountRepository(LINKED_BOTH, onUnlink = { throw NETWORK_ERROR })
            val viewModel = createViewModel(accountRepository)
            val signOutErrors = collectDomainErrors(viewModel)
            val unlinkErrors = collectDomainErrors(viewModel.unlinkErrors)

            viewModel.confirmUnlink(LoginMethod.GOOGLE)

            assertEquals(LINKED_BOTH, viewModel.state.value.loginMethods)
            assertNull(viewModel.state.value.dialog)
            assertEquals(listOf<MinoDomainException>(NETWORK_ERROR), unlinkErrors)
            assertEquals(emptyList<MinoDomainException>(), signOutErrors)

            viewModel.confirmUnlink(LoginMethod.GOOGLE)
            assertEquals(2, accountRepository.unlinkRequests.size)
        }

    @Test
    fun `UX-003 해제를 처리하는 동안 해제나 로그아웃을 다시 확인해도 한 번만 처리한다`() =
        runTest(testDispatcher) {
            val response = CompletableDeferred<Unit>()
            val accountRepository = FakeAccountRepository(LINKED_BOTH, onUnlink = { response.await() })
            val sessionRepository = FakeSessionRepository()
            val viewModel = createViewModel(accountRepository, sessionRepository)

            viewModel.confirmUnlink(LoginMethod.GOOGLE)
            viewModel.processIntent(AccountIntent.OnDialogConfirmed)
            viewModel.confirmUnlink(LoginMethod.KAKAO)
            viewModel.confirmSignOut()
            response.complete(Unit)

            assertEquals(listOf(LoginMethod.GOOGLE), accountRepository.unlinkRequests)
            assertEquals(0, sessionRepository.logoutCount)
        }

    @Test
    fun `UX-003 해제가 1초를 넘으면 진행을 보이고 끝나면 거둔다`() =
        runTest(testDispatcher) {
            val response = CompletableDeferred<Unit>()
            val viewModel = createViewModel(FakeAccountRepository(LINKED_BOTH, onUnlink = { response.await() }))

            viewModel.confirmUnlink(LoginMethod.GOOGLE)
            advanceTimeBy(PROGRESS_DELAY_MILLIS - 1)
            assertFalse(viewModel.state.value.isProgressVisible)

            advanceTimeBy(2)
            assertTrue(viewModel.state.value.isProgressVisible)

            response.complete(Unit)
            assertFalse(viewModel.state.value.isProgressVisible)
        }

    @Test
    fun `FR-018 수단을 다시 읽지 못하면 추가와 해제를 막는다`() {
        val accountRepository = FakeAccountRepository(listOf(LoginMethod.KAKAO, LoginMethod.APPLE))
        val viewModel = createViewModel(accountRepository)

        accountRepository.failure = NETWORK_ERROR
        viewModel.processIntent(AccountIntent.OnScreenResumed)
        viewModel.confirmUnlink(LoginMethod.KAKAO)

        assertEquals(emptyList<SocialProvider>(), viewModel.state.value.addableProviders)
        assertFalse(viewModel.state.value.canUnlink)
        assertEquals(emptyList<LoginMethod>(), accountRepository.unlinkRequests)
    }

    @Test
    fun `TS-002 로그아웃을 확인하면 한 번 처리하고 화면 이동이나 실패 안내를 내보내지 않는다`() =
        runTest(testDispatcher) {
            val sessionRepository = FakeSessionRepository()
            val viewModel = createViewModel(sessionRepository = sessionRepository)
            val effects = collectEffects(viewModel)
            val domainErrors = collectDomainErrors(viewModel)

            viewModel.processIntent(AccountIntent.OnSignOutClick)
            assertEquals(AccountDialog.SignOut, viewModel.state.value.dialog)
            assertEquals(0, sessionRepository.logoutCount)
            viewModel.processIntent(AccountIntent.OnDialogConfirmed)

            assertEquals(1, sessionRepository.logoutCount)
            assertEquals(emptyList<AccountSideEffect>(), effects)
            assertEquals(emptyList<MinoDomainException>(), domainErrors)
        }

    @Test
    fun `TS-003 로그아웃 확인을 취소하면 대화상자만 닫는다`() {
        val sessionRepository = FakeSessionRepository()
        val viewModel = createViewModel(sessionRepository = sessionRepository)

        viewModel.processIntent(AccountIntent.OnSignOutClick)
        viewModel.processIntent(AccountIntent.OnDialogDismissed)

        assertNull(viewModel.state.value.dialog)
        assertEquals(0, sessionRepository.logoutCount)
    }

    @Test
    fun `TS-006 EC-001 로그아웃에 실패하면 대화상자를 닫고 알리며 다시 누르면 다시 시도한다`() =
        runTest(testDispatcher) {
            val sessionRepository = FakeSessionRepository { throw NETWORK_ERROR }
            val viewModel = createViewModel(sessionRepository = sessionRepository)
            val domainErrors = collectDomainErrors(viewModel)
            val unlinkErrors = collectDomainErrors(viewModel.unlinkErrors)

            viewModel.confirmSignOut()
            assertNull(viewModel.state.value.dialog)
            assertEquals(listOf<MinoDomainException>(NETWORK_ERROR), domainErrors)
            assertEquals(emptyList<MinoDomainException>(), unlinkErrors)

            viewModel.confirmSignOut()
            assertEquals(2, sessionRepository.logoutCount)
        }

    @Test
    fun `EC-004 로그아웃을 처리하는 동안 다시 확인해도 한 번만 처리한다`() =
        runTest(testDispatcher) {
            val response = CompletableDeferred<Unit>()
            val sessionRepository = FakeSessionRepository { response.await() }
            val viewModel = createViewModel(sessionRepository = sessionRepository)

            viewModel.confirmSignOut()
            viewModel.processIntent(AccountIntent.OnDialogConfirmed)
            viewModel.confirmSignOut()
            response.complete(Unit)

            assertEquals(1, sessionRepository.logoutCount)
        }

    @Test
    fun `UX-003 로그아웃이 1초를 넘으면 진행을 보이고 실패하면 거둔다`() =
        runTest(testDispatcher) {
            val response = CompletableDeferred<Unit>()
            val viewModel = createViewModel(sessionRepository = FakeSessionRepository { response.await() })

            viewModel.confirmSignOut()
            advanceTimeBy(PROGRESS_DELAY_MILLIS - 1)
            assertFalse(viewModel.state.value.isProgressVisible)

            advanceTimeBy(2)
            assertTrue(viewModel.state.value.isProgressVisible)

            response.completeExceptionally(NETWORK_ERROR)
            assertFalse(viewModel.state.value.isProgressVisible)
        }

    @Test
    fun `수단을 읽지 못해도 로그아웃할 수 있다`() {
        val sessionRepository = FakeSessionRepository()
        val viewModel = createViewModel(FakeAccountRepository(failure = NETWORK_ERROR), sessionRepository)

        viewModel.confirmSignOut()

        assertEquals(1, sessionRepository.logoutCount)
    }

    @Test
    fun `FR-007 회원 탈퇴를 누르면 묻지 않고 안내 화면으로 간다`() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()

            viewModel.processIntent(AccountIntent.OnWithdrawClick)

            assertNull(viewModel.state.value.dialog)
            assertEquals(AccountSideEffect.NavigateToWithdraw, viewModel.sideEffect.first())
        }

    /** 화면이 보인 뒤의 상태로 돌려준다. */
    private fun createViewModel(
        accountRepository: AccountRepository = FakeAccountRepository(),
        sessionRepository: SessionRepository = FakeSessionRepository(),
    ) = AccountViewModel(
        accountRepository = accountRepository,
        logout = LogoutUseCase(sessionRepository),
        loginLauncher = StubLoginLauncher,
    ).apply { processIntent(AccountIntent.OnScreenResumed) }

    private fun AccountViewModel.confirmSignOut() {
        processIntent(AccountIntent.OnSignOutClick)
        processIntent(AccountIntent.OnDialogConfirmed)
    }

    private fun AccountViewModel.confirmUnlink(method: LoginMethod) {
        processIntent(AccountIntent.OnUnlinkClick(method))
        processIntent(AccountIntent.OnDialogConfirmed)
    }

    /** 추가 창이 `RESULT_OK`로 닫히면 결과가 먼저 오고 화면이 다시 보인다. */
    private fun AccountViewModel.returnFromAddMethod(provider: SocialProvider?) {
        processIntent(AccountIntent.OnMethodAdded(provider))
        processIntent(AccountIntent.OnScreenResumed)
    }

    private fun TestScope.collectEffects(viewModel: AccountViewModel): List<AccountSideEffect> {
        val effects = mutableListOf<AccountSideEffect>()
        backgroundScope.launch { viewModel.sideEffect.toList(effects) }
        return effects
    }

    private fun TestScope.collectDomainErrors(emitter: DomainErrorEmitter): List<MinoDomainException> {
        val errors = mutableListOf<MinoDomainException>()
        backgroundScope.launch { emitter.domainErrors.toList(errors) }
        return errors
    }

    /** 실제 계약처럼 해제에 성공해야 서버의 목록에서 빠진다. */
    private class FakeAccountRepository(
        var methods: List<LoginMethod> = listOf(LoginMethod.KAKAO),
        var failure: MinoDomainException? = null,
        private val onUnlink: suspend () -> Unit = {},
    ) : AccountRepository {
        val unlinkRequests = mutableListOf<LoginMethod>()

        override suspend fun getLoginMethods(): List<LoginMethod> = failure?.let { throw it } ?: methods

        override suspend fun link(credential: SocialCredential): LinkLoginMethodResult = error("unused")

        override suspend fun unlink(method: LoginMethod) {
            unlinkRequests += method
            onUnlink()
            methods = methods - method
        }
    }

    private object StubLoginLauncher : LoginLauncher {
        override fun launch(
            activity: Activity,
            resultLauncher: ActivityResultLauncher<Intent>?,
            withFinish: Boolean,
            intentBuilder: (Intent.() -> Intent)?,
        ) = Unit
    }

    private class FakeSessionRepository(
        private val onLogout: suspend () -> Unit = {},
    ) : SessionRepository {
        var logoutCount: Int = 0
            private set

        override suspend fun logout() {
            logoutCount++
            onLogout()
        }

        override fun observeState(): Flow<SessionState> = error("unused")

        override suspend fun currentState(): SessionState = error("unused")

        override suspend fun startGuestSession(): Unit = error("unused")

        override suspend fun resumeLegacySession(): Unit = error("unused")

        override suspend fun login(credential: SocialCredential): Unit = error("unused")

        override suspend fun withdraw(): Unit = error("unused")

        override suspend fun consumeEndReason(): SessionEndReason? = error("unused")
    }

    private companion object {
        const val PROGRESS_DELAY_MILLIS = 1_000L
        val LINKED_BOTH = listOf(LoginMethod.KAKAO, LoginMethod.GOOGLE)
        val NETWORK_ERROR = MinoDomainException.Network(IOException())
    }
}
