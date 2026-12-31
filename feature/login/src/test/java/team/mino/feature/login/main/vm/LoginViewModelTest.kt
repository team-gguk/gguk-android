package team.mino.feature.login.main.vm

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
import team.mino.core.domain.model.LoginAccountKind
import team.mino.core.domain.model.LoginMethod
import team.mino.core.domain.model.OnboardingProgress
import team.mino.core.domain.model.OnboardingStep
import team.mino.core.domain.model.Profile
import team.mino.core.domain.model.ProfileAvatar
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.model.SocialLoginProvider
import team.mino.core.domain.repository.AccountRepository
import team.mino.core.domain.repository.OnboardingProgressRepository
import team.mino.core.domain.repository.ProfileRepository
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.domain.usecase.ConfirmLoginProfileUseCase
import team.mino.core.domain.usecase.LoginUseCase
import team.mino.core.domain.usecase.StartGuestSessionUseCase
import team.mino.core.errorhandling.MinoDomainException
import team.mino.core.navigation.activity.launcher.LOGIN_ENTRY_ADD_METHOD
import team.mino.core.navigation.activity.launcher.LOGIN_ENTRY_START
import team.mino.core.navigation.activity.launcher.LOGIN_PROVIDER_GOOGLE
import team.mino.core.navigation.activity.launcher.LOGIN_PROVIDER_KAKAO
import team.mino.feature.login.auth.SocialLoginOutcome
import team.mino.feature.login.main.model.LoginEntry
import java.io.IOException

/**
 * 인증 화면은 Activity가 있어야 열린다. ViewModel은 [LoginSideEffect.RequestIdToken]으로 요청만 하고, 결과는 화면이
 * [LoginIntent.SocialLoginFinished]로 돌려준다.
 */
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
            val viewModel = createViewModel(repository)
            val effects = mutableListOf<LoginSideEffect>()
            backgroundScope.launch { viewModel.sideEffect.toList(effects) }

            viewModel.processIntent(LoginIntent.BrowseClicked)
            viewModel.processIntent(LoginIntent.BrowseClicked)
            response.complete(Unit)

            assertEquals(1, repository.startCount)
            assertEquals(listOf<LoginSideEffect>(LoginSideEffect.Finish), effects)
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
                val viewModel = createViewModel(repository)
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
            val viewModel = createViewModel(repository)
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
                val viewModel = createViewModel(repository)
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
            val viewModel = createViewModel(repository)
            val effects = mutableListOf<LoginSideEffect>()
            backgroundScope.launch { viewModel.sideEffect.toList(effects) }

            assertEquals(1, repository.consumeCount)
            assertEquals(emptyList<LoginSideEffect>(), effects)
        }

    @Test
    fun `TS-002 고른 수단으로 인증을 요청하고 받은 토큰으로 로그인한 뒤 결과를 싣고 끝난다`() =
        runTest(testDispatcher) {
            val providers = mapOf(
                SocialProvider.Kakao to SocialLoginProvider.KAKAO,
                SocialProvider.Google to SocialLoginProvider.GOOGLE,
            )
            providers.forEach { (provider, credentialProvider) ->
                val repository = FakeSessionRepository()
                val viewModel = createViewModel(repository, FakeProfileRepository(repository, profile = null))
                val effects = collectEffects(viewModel)

                viewModel.processIntent(LoginIntent.SocialLoginClicked(provider))
                assertEquals(listOf<LoginSideEffect>(LoginSideEffect.RequestIdToken(provider)), effects)
                assertEquals(emptyList<SocialCredential>(), repository.loginRequests)

                viewModel.processIntent(LoginIntent.SocialLoginFinished(SocialLoginOutcome.Success(ID_TOKEN)))
                assertEquals(listOf(SocialCredential(credentialProvider, ID_TOKEN)), repository.loginRequests)
                assertEquals(0, repository.startCount)
                assertEquals(
                    LoginSideEffect.FinishWithLogin(
                        provider = provider,
                        hasProfile = false,
                        accountKind = LoginAccountKind.UNKNOWN,
                    ),
                    effects.last(),
                )
                assertEquals(2, effects.size)
            }
        }

    @Test
    fun `TS-003 UX-005 비회원이 프로필 있는 기존 계정으로 로그인하면 그 사실을 결과에 싣는다`() =
        runTest(testDispatcher) {
            val repository = FakeSessionRepository(state = GUEST)
            val viewModel = createViewModel(repository)
            val effects = collectEffects(viewModel)

            viewModel.logIn(SocialProvider.Kakao)

            assertEquals(
                LoginSideEffect.FinishWithLogin(
                    provider = SocialProvider.Kakao,
                    hasProfile = true,
                    accountKind = LoginAccountKind.EXISTING,
                ),
                effects.last(),
            )
        }

    @Test
    fun `TS-007 인증을 취소하면 안내 없이 돌아와 다시 로그인할 수 있다`() =
        runTest(testDispatcher) {
            val repository = FakeSessionRepository()
            val viewModel = createViewModel(repository)
            val effects = collectEffects(viewModel)
            val request = LoginSideEffect.RequestIdToken(SocialProvider.Kakao)

            viewModel.processIntent(LoginIntent.SocialLoginClicked(SocialProvider.Kakao))
            viewModel.processIntent(LoginIntent.SocialLoginFinished(SocialLoginOutcome.Cancelled))

            assertEquals(LoginStep.Idle, viewModel.state.value.step)
            assertEquals(listOf<LoginSideEffect>(request), effects)
            assertEquals(emptyList<SocialCredential>(), repository.loginRequests)

            viewModel.processIntent(LoginIntent.SocialLoginClicked(SocialProvider.Kakao))
            assertEquals(listOf<LoginSideEffect>(request, request), effects)
        }

    @Test
    fun `TS-006 UX-002 인증에 실패하면 연결 문제인지 구분해 안내하고 화면에 머문다`() =
        runTest(testDispatcher) {
            listOf(true, false).forEach { isNetwork ->
                val repository = FakeSessionRepository()
                val viewModel = createViewModel(repository)
                val effects = collectEffects(viewModel)

                viewModel.processIntent(LoginIntent.SocialLoginClicked(SocialProvider.Google))
                viewModel.processIntent(LoginIntent.SocialLoginFinished(SocialLoginOutcome.Failed(isNetwork)))

                assertEquals(LoginStep.Idle, viewModel.state.value.step)
                assertEquals(LoginSideEffect.ShowLoginFailed(isNetwork), effects.last())
                assertEquals(2, effects.size)
                assertEquals(emptyList<SocialCredential>(), repository.loginRequests)
            }
        }

    @Test
    fun `TS-006 UX-002 서버가 로그인을 받지 못하면 연결 문제인지 구분해 안내하고 화면에 머문다`() =
        runTest(testDispatcher) {
            val failures = listOf(
                MinoDomainException.Network(IOException()) to true,
                MinoDomainException.Http(code = 500, cause = IOException()) to false,
                MinoDomainException.Auth(IOException()) to false,
            )
            failures.forEach { (error, isNetwork) ->
                val repository = FakeSessionRepository(onLogin = { throw error })
                val viewModel = createViewModel(repository)
                val effects = collectEffects(viewModel)

                viewModel.logIn(SocialProvider.Kakao)

                assertEquals(LoginStep.Idle, viewModel.state.value.step)
                assertFalse(viewModel.state.value.isMigrationFailed)
                assertEquals(LoginSideEffect.ShowLoginFailed(isNetwork), effects.last())
                assertEquals(2, effects.size)
            }
        }

    @Test
    fun `TS-008 로그인의 어느 단계에서도 다른 로그인과 둘러보기를 무시한다`() =
        runTest(testDispatcher) {
            val loginResponse = CompletableDeferred<Unit>()
            val profileResponse = CompletableDeferred<Unit>()
            val repository = FakeSessionRepository(onLogin = { loginResponse.await() })
            val viewModel =
                createViewModel(repository, FakeProfileRepository(repository) { profileResponse.await() })
            val effects = collectEffects(viewModel)

            viewModel.processIntent(LoginIntent.SocialLoginClicked(SocialProvider.Kakao))
            assertEquals(LoginStep.Authenticating(SocialProvider.Kakao), viewModel.state.value.step)
            viewModel.pressEveryChoice()

            viewModel.processIntent(LoginIntent.SocialLoginFinished(SocialLoginOutcome.Success(ID_TOKEN)))
            assertEquals(LoginStep.SigningIn(SocialProvider.Kakao), viewModel.state.value.step)
            viewModel.pressEveryChoice()

            loginResponse.complete(Unit)
            assertEquals(LoginStep.ConfirmingProfile, viewModel.state.value.step)
            viewModel.pressEveryChoice()
            assertEquals(
                listOf<LoginSideEffect>(LoginSideEffect.RequestIdToken(SocialProvider.Kakao)),
                effects,
            )

            profileResponse.complete(Unit)
            assertEquals(1, repository.loginRequests.size)
            assertEquals(0, repository.startCount)
            assertEquals(2, effects.size)
        }

    @Test
    fun `FR-007 비회원 세션을 발급하는 동안 소셜 로그인을 무시한다`() =
        runTest(testDispatcher) {
            val response = CompletableDeferred<Unit>()
            val viewModel = createViewModel(FakeSessionRepository { response.await() })
            val effects = collectEffects(viewModel)

            viewModel.processIntent(LoginIntent.BrowseClicked)
            viewModel.processIntent(LoginIntent.SocialLoginClicked(SocialProvider.Kakao))
            response.complete(Unit)

            assertEquals(listOf<LoginSideEffect>(LoginSideEffect.Finish), effects)
        }

    @Test
    fun `이미 회원인 채 열리면 로그인하지 않고 프로필만 확인해 수단 없이 끝난다`() =
        runTest(testDispatcher) {
            val repository = FakeSessionRepository(state = MEMBER)
            val profileRepository = FakeProfileRepository(repository)
            val viewModel = createViewModel(repository, profileRepository)
            val effects = collectEffects(viewModel)

            val finish = effects.single() as LoginSideEffect.FinishWithLogin
            assertNull(finish.provider)
            assertTrue(finish.hasProfile)
            assertEquals(1, profileRepository.refreshCount)
            assertEquals(emptyList<SocialCredential>(), repository.loginRequests)
        }

    @Test
    fun `TS-033 프로필을 확인하지 못하면 머물러 알리고 다시 로그인하지 않은 채 확인만 되풀이한다`() =
        runTest(testDispatcher) {
            var isConnected = false
            val repository = FakeSessionRepository(state = GUEST)
            val profileRepository = FakeProfileRepository(repository) {
                if (!isConnected) throw MinoDomainException.Network(IOException())
            }
            val viewModel = createViewModel(repository, profileRepository)
            val effects = collectEffects(viewModel)
            val request = LoginSideEffect.RequestIdToken(SocialProvider.Kakao)

            viewModel.logIn(SocialProvider.Kakao)
            assertTrue(viewModel.state.value.isProfileCheckFailed)

            // 이미 회원이라 여기서 로그인을 다시 시작하면 세션 계약을 어긴다.
            viewModel.pressEveryChoice()
            assertEquals(listOf<LoginSideEffect>(request), effects)
            assertEquals(0, repository.startCount)

            isConnected = true
            viewModel.processIntent(LoginIntent.ProfileCheckRetryClicked)

            assertFalse(viewModel.state.value.isProfileCheckFailed)
            assertEquals(2, profileRepository.refreshCount)
            assertEquals(1, repository.loginRequests.size)
            assertEquals(
                listOf(
                    request,
                    LoginSideEffect.FinishWithLogin(
                        provider = SocialProvider.Kakao,
                        hasProfile = true,
                        accountKind = LoginAccountKind.EXISTING,
                    ),
                ),
                effects,
            )
        }

    @Test
    fun `TS-010 TS-011 초대로 왔으면 둘러보기 전에 먼저 묻고 계속을 고르면 발급한다`() =
        runTest(testDispatcher) {
            val repository = FakeSessionRepository()
            val viewModel = createViewModel(repository, hasInvite = true)
            val effects = collectEffects(viewModel)

            viewModel.processIntent(LoginIntent.BrowseClicked)
            assertTrue(viewModel.state.value.isInviteConfirmVisible)
            assertEquals(0, repository.startCount)
            assertEquals(emptyList<LoginSideEffect>(), effects)

            viewModel.processIntent(LoginIntent.InviteBrowseConfirmed)
            assertFalse(viewModel.state.value.isInviteConfirmVisible)
            assertEquals(1, repository.startCount)
            assertEquals(listOf<LoginSideEffect>(LoginSideEffect.Finish), effects)
        }

    @Test
    fun `TS-012 초대 확인을 닫으면 발급하지 않고 화면에 머문다`() =
        runTest(testDispatcher) {
            val repository = FakeSessionRepository()
            val viewModel = createViewModel(repository, hasInvite = true)
            val effects = collectEffects(viewModel)

            viewModel.processIntent(LoginIntent.BrowseClicked)
            viewModel.processIntent(LoginIntent.InviteConfirmDismissed)

            assertFalse(viewModel.state.value.isInviteConfirmVisible)
            assertEquals(0, repository.startCount)
            assertEquals(emptyList<LoginSideEffect>(), effects)
        }

    @Test
    fun `TS-009 초대 없이 왔으면 묻지 않고 발급한다`() =
        runTest(testDispatcher) {
            val repository = FakeSessionRepository()
            val viewModel = createViewModel(repository)

            viewModel.processIntent(LoginIntent.BrowseClicked)

            assertFalse(viewModel.state.value.isInviteConfirmVisible)
            assertEquals(1, repository.startCount)
        }

    @Test
    fun `UX-008 초대를 확인한 뒤 실패한 발급을 다시 시도하면 다시 묻지 않는다`() =
        runTest(testDispatcher) {
            var isConnected = false
            val repository = FakeSessionRepository {
                if (!isConnected) throw MinoDomainException.Network(IOException())
            }
            val viewModel = createViewModel(repository, hasInvite = true)
            val effects = collectEffects(viewModel)

            viewModel.processIntent(LoginIntent.BrowseClicked)
            viewModel.processIntent(LoginIntent.InviteBrowseConfirmed)
            isConnected = true
            viewModel.processIntent(LoginIntent.BrowseClicked)

            assertFalse(viewModel.state.value.isInviteConfirmVisible)
            assertEquals(2, repository.startCount)
            assertEquals(listOf<LoginSideEffect>(LoginSideEffect.Finish), effects)
        }

    @Test
    fun `UX-003 세션 없이 로그인하면 1초를 넘을 때 누른 버튼에만 진행을 보인다`() =
        runTest(testDispatcher) {
            val repository = FakeSessionRepository(onLogin = { CompletableDeferred<Unit>().await() })
            val viewModel = createViewModel(repository)

            viewModel.logIn(SocialProvider.Google)
            advanceTimeBy(PROGRESS_DELAY_MILLIS - 1)
            assertNull(viewModel.state.value.loadingProvider)

            advanceTimeBy(2)
            assertEquals(SocialProvider.Google, viewModel.state.value.loadingProvider)
            assertFalse(viewModel.state.value.isMigrating)
        }

    @Test
    fun `TS-038 UX-003 비회원 세션 발급이 1초를 넘으면 둘러보기 버튼에 진행을 보이고 실패하면 거둔다`() =
        runTest(testDispatcher) {
            val response = CompletableDeferred<Unit>()
            val viewModel = createViewModel(FakeSessionRepository { response.await() })

            viewModel.processIntent(LoginIntent.BrowseClicked)
            advanceTimeBy(PROGRESS_DELAY_MILLIS - 1)
            assertFalse(viewModel.state.value.isBrowseLoading)

            advanceTimeBy(2)
            assertTrue(viewModel.state.value.isBrowseLoading)
            assertNull(viewModel.state.value.loadingProvider)

            response.completeExceptionally(MinoDomainException.Network(IOException()))
            assertFalse(viewModel.state.value.isBrowseLoading)
        }

    @Test
    fun `TS-029 UX-003 비회원이 로그인하면 1초를 넘을 때 옮기는 중임을 보이고 끝나면 거둔다`() =
        runTest(testDispatcher) {
            val response = CompletableDeferred<Unit>()
            val repository = FakeSessionRepository(state = GUEST, onLogin = { response.await() })
            val viewModel = createViewModel(repository)

            viewModel.logIn(SocialProvider.Kakao)
            advanceTimeBy(PROGRESS_DELAY_MILLIS - 1)
            assertFalse(viewModel.state.value.isMigrating)

            advanceTimeBy(2)
            assertTrue(viewModel.state.value.isMigrating)

            response.completeExceptionally(MinoDomainException.Network(IOException()))
            assertFalse(viewModel.state.value.isMigrating)
        }

    @Test
    fun `TS-028 UX-010 비회원의 로그인이 5xx로 실패하면 이전 실패를 알리고 인증부터 다시 시도한다`() =
        runTest(testDispatcher) {
            val repository = FakeSessionRepository(
                state = GUEST,
                onLogin = { throw MinoDomainException.Http(code = 503, cause = IOException()) },
            )
            val viewModel = createViewModel(repository)
            val effects = collectEffects(viewModel)
            val request = LoginSideEffect.RequestIdToken(SocialProvider.Kakao)

            viewModel.logIn(SocialProvider.Kakao)
            assertTrue(viewModel.state.value.isMigrationFailed)
            assertEquals(listOf<LoginSideEffect>(request), effects)

            viewModel.processIntent(LoginIntent.MigrationRetryClicked)
            assertFalse(viewModel.state.value.isMigrationFailed)
            assertEquals(listOf<LoginSideEffect>(request, request), effects)
            assertEquals(1, repository.loginRequests.size)
        }

    @Test
    fun `UX-010 이전 실패를 나중에 하기로 닫으면 비회원인 채 머문다`() =
        runTest(testDispatcher) {
            val repository = FakeSessionRepository(
                state = GUEST,
                onLogin = { throw MinoDomainException.Http(code = 500, cause = IOException()) },
            )
            val viewModel = createViewModel(repository)
            val effects = collectEffects(viewModel)

            viewModel.logIn(SocialProvider.Kakao)
            viewModel.processIntent(LoginIntent.MigrationErrorDismissed)

            assertFalse(viewModel.state.value.isMigrationFailed)
            assertEquals(LoginStep.Idle, viewModel.state.value.step)
            assertEquals(1, effects.size)
            assertEquals(GUEST, repository.currentState())
        }

    @Test
    fun `UX-002 비회원의 로그인이 5xx가 아닌 이유로 실패하면 로그인 실패로 안내한다`() =
        runTest(testDispatcher) {
            val failures = listOf(
                MinoDomainException.Network(IOException()) to true,
                MinoDomainException.Http(code = 400, cause = IOException()) to false,
                MinoDomainException.Auth(IOException()) to false,
            )
            failures.forEach { (error, isNetwork) ->
                val viewModel = createViewModel(FakeSessionRepository(state = GUEST, onLogin = { throw error }))
                val effects = collectEffects(viewModel)

                viewModel.logIn(SocialProvider.Kakao)

                assertFalse(viewModel.state.value.isMigrationFailed)
                assertEquals(LoginSideEffect.ShowLoginFailed(isNetwork), effects.last())
            }
        }

    @Test
    fun `FR-014 수단 추가로 열리면 회원이어도 프로필을 확인하지 않고 고르기를 기다린다`() =
        runTest(testDispatcher) {
            val repository = FakeSessionRepository(state = MEMBER)
            val profileRepository = FakeProfileRepository(repository)
            val viewModel = createAddMethodViewModel(repository, profileRepository = profileRepository)
            val effects = collectEffects(viewModel)

            assertEquals(LoginEntry.AddMethod, viewModel.state.value.entry)
            assertEquals(LoginStep.Idle, viewModel.state.value.step)
            assertEquals(0, profileRepository.refreshCount)
            assertEquals(emptyList<LoginSideEffect>(), effects)
        }

    @Test
    fun `TS-020 FR-015 전달받은 수단만 보인다`() {
        val expected = mapOf(
            listOf(LOGIN_PROVIDER_GOOGLE) to listOf(SocialProvider.Google),
            listOf(LOGIN_PROVIDER_KAKAO) to listOf(SocialProvider.Kakao),
            listOf(LOGIN_PROVIDER_KAKAO, LOGIN_PROVIDER_GOOGLE) to listOf(SocialProvider.Kakao, SocialProvider.Google),
        )
        expected.forEach { (keys, providers) ->
            val viewModel = createAddMethodViewModel(FakeSessionRepository(state = MEMBER), providers = keys)

            assertEquals(providers, viewModel.state.value.providers)
        }
    }

    @Test
    fun `TS-018 FR-014 받은 토큰을 지금 계정에 연결하고 연결한 수단을 싣고 끝난다`() =
        runTest(testDispatcher) {
            val providers = mapOf(
                SocialProvider.Kakao to SocialLoginProvider.KAKAO,
                SocialProvider.Google to SocialLoginProvider.GOOGLE,
            )
            providers.forEach { (provider, credentialProvider) ->
                val repository = FakeSessionRepository(state = MEMBER)
                val profileRepository = FakeProfileRepository(repository)
                val accountRepository = FakeAccountRepository { LinkLoginMethodResult.LINKED }
                val viewModel = createAddMethodViewModel(repository, accountRepository, profileRepository)
                val effects = collectEffects(viewModel)

                viewModel.logIn(provider)

                assertEquals(listOf(SocialCredential(credentialProvider, ID_TOKEN)), accountRepository.linkRequests)
                assertEquals(
                    listOf(LoginSideEffect.RequestIdToken(provider), LoginSideEffect.FinishWithLink(provider)),
                    effects,
                )
                // 로그인 상태와 기록은 그대로다.
                assertEquals(emptyList<SocialCredential>(), repository.loginRequests)
                assertEquals(0, profileRepository.refreshCount)
            }
        }

    @Test
    fun `R-003 같은 종류가 이미 연결돼 있었으면 수단 없이 끝난다`() =
        runTest(testDispatcher) {
            val viewModel = createAddMethodViewModel(
                accountRepository = FakeAccountRepository { LinkLoginMethodResult.ALREADY_LINKED },
            )
            val effects = collectEffects(viewModel)

            viewModel.logIn(SocialProvider.Google)

            assertEquals(
                listOf(
                    LoginSideEffect.RequestIdToken(SocialProvider.Google),
                    LoginSideEffect.FinishWithLink(provider = null),
                ),
                effects,
            )
        }

    @Test
    fun `TS-024 EC-015 다른 꾹 계정에서 쓰는 수단이면 시트에 머물며 그 사실을 알린다`() =
        runTest(testDispatcher) {
            val viewModel = createAddMethodViewModel(
                accountRepository = FakeAccountRepository { LinkLoginMethodResult.USED_BY_OTHER_ACCOUNT },
            )
            val effects = collectEffects(viewModel)

            viewModel.logIn(SocialProvider.Google)

            assertEquals(LoginStep.Idle, viewModel.state.value.step)
            assertEquals(
                listOf(
                    LoginSideEffect.RequestIdToken(SocialProvider.Google),
                    LoginSideEffect.ShowUsedByOtherAccount,
                ),
                effects,
            )
        }

    @Test
    fun `TS-023 수단 추가의 인증을 취소하면 연결하지 않고 알리지도 않는다`() =
        runTest(testDispatcher) {
            val accountRepository = FakeAccountRepository()
            val viewModel = createAddMethodViewModel(accountRepository = accountRepository)
            val effects = collectEffects(viewModel)

            viewModel.processIntent(LoginIntent.SocialLoginClicked(SocialProvider.Google))
            viewModel.processIntent(LoginIntent.SocialLoginFinished(SocialLoginOutcome.Cancelled))

            assertEquals(LoginStep.Idle, viewModel.state.value.step)
            assertEquals(emptyList<SocialCredential>(), accountRepository.linkRequests)
            assertEquals(
                listOf<LoginSideEffect>(LoginSideEffect.RequestIdToken(SocialProvider.Google)),
                effects,
            )
        }

    @Test
    fun `TS-023 UX-002 수단 추가의 인증에 실패하면 연결하지 않고 시트에 머물며 알린다`() =
        runTest(testDispatcher) {
            listOf(true, false).forEach { isNetwork ->
                val accountRepository = FakeAccountRepository()
                val viewModel = createAddMethodViewModel(accountRepository = accountRepository)
                val effects = collectEffects(viewModel)

                viewModel.processIntent(LoginIntent.SocialLoginClicked(SocialProvider.Google))
                viewModel.processIntent(LoginIntent.SocialLoginFinished(SocialLoginOutcome.Failed(isNetwork)))

                assertEquals(LoginStep.Idle, viewModel.state.value.step)
                assertEquals(emptyList<SocialCredential>(), accountRepository.linkRequests)
                assertEquals(
                    listOf(
                        LoginSideEffect.RequestIdToken(SocialProvider.Google),
                        LoginSideEffect.ShowLoginFailed(isNetwork),
                    ),
                    effects,
                )
            }
        }

    @Test
    fun `TS-023 FR-018 연결 요청이 실패하면 시트에 머물며 알리고 다시 시도할 수 있다`() =
        runTest(testDispatcher) {
            val failures = listOf(
                MinoDomainException.Network(IOException()) to true,
                MinoDomainException.Http(code = 502, cause = IOException()) to false,
                MinoDomainException.Auth(IOException()) to false,
            )
            failures.forEach { (error, isNetwork) ->
                val accountRepository = FakeAccountRepository { throw error }
                val viewModel = createAddMethodViewModel(accountRepository = accountRepository)
                val effects = collectEffects(viewModel)

                viewModel.logIn(SocialProvider.Google)

                assertEquals(LoginStep.Idle, viewModel.state.value.step)
                assertFalse(viewModel.state.value.isMigrationFailed)
                assertEquals(LoginSideEffect.ShowLoginFailed(isNetwork), effects.last())
                assertEquals(2, effects.size)

                viewModel.logIn(SocialProvider.Google)
                assertEquals(2, accountRepository.linkRequests.size)
            }
        }

    @Test
    fun `UX-003 연결하는 동안 다시 눌러도 한 번만 처리하고 1초를 넘으면 누른 버튼에 진행을 보인다`() =
        runTest(testDispatcher) {
            val response = CompletableDeferred<LinkLoginMethodResult>()
            val accountRepository = FakeAccountRepository { response.await() }
            val viewModel = createAddMethodViewModel(accountRepository = accountRepository)
            val effects = collectEffects(viewModel)

            viewModel.logIn(SocialProvider.Google)
            assertTrue(viewModel.state.value.isInProgress)
            viewModel.logIn(SocialProvider.Kakao)

            advanceTimeBy(PROGRESS_DELAY_MILLIS - 1)
            assertNull(viewModel.state.value.loadingProvider)
            advanceTimeBy(2)
            assertEquals(SocialProvider.Google, viewModel.state.value.loadingProvider)
            assertFalse(viewModel.state.value.isMigrating)

            response.complete(LinkLoginMethodResult.USED_BY_OTHER_ACCOUNT)
            assertNull(viewModel.state.value.loadingProvider)
            assertEquals(1, accountRepository.linkRequests.size)
            assertEquals(2, effects.size)
        }

    /** 수단 추가는 회원일 때만 연다. */
    private fun createAddMethodViewModel(
        repository: FakeSessionRepository = FakeSessionRepository(state = MEMBER),
        accountRepository: FakeAccountRepository = FakeAccountRepository(),
        profileRepository: FakeProfileRepository = FakeProfileRepository(repository),
        providers: List<String> = listOf(LOGIN_PROVIDER_KAKAO, LOGIN_PROVIDER_GOOGLE),
    ): LoginViewModel =
        createViewModel(
            repository = repository,
            profileRepository = profileRepository,
            entry = LOGIN_ENTRY_ADD_METHOD,
            providers = providers,
            accountRepository = accountRepository,
        )

    /**
     * [hasInvite]는 시작 라우트의 프로퍼티 이름으로 넣는다. JVM 테스트의 `Bundle`은 스텁이라 `toRoute`로는
     * 값을 읽을 수 없으므로, ViewModel은 `ShareReceiverViewModel`처럼 핸들에서 직접 읽어야 한다.
     * [entry]와 [providers]도 같다. `List<String>` 인자는 내비게이션이 핸들에 `Array<String>`으로 넣는다.
     */
    private fun createViewModel(
        repository: FakeSessionRepository,
        profileRepository: FakeProfileRepository = FakeProfileRepository(repository),
        hasInvite: Boolean = false,
        entry: String = LOGIN_ENTRY_START,
        providers: List<String> = emptyList(),
        accountRepository: AccountRepository = FakeAccountRepository(),
    ): LoginViewModel =
        LoginViewModel(
            savedStateHandle =
                SavedStateHandle(
                    mapOf("entry" to entry, "hasInvite" to hasInvite, "providers" to providers.toTypedArray()),
                ),
            startGuestSession = StartGuestSessionUseCase(repository),
            login = LoginUseCase(sessionRepository = repository, profileRepository = profileRepository),
            confirmLoginProfile =
                ConfirmLoginProfileUseCase(
                    profileRepository = profileRepository,
                    onboardingProgressRepository = FakeOnboardingProgressRepository(),
                ),
            sessionRepository = repository,
            accountRepository = accountRepository,
        )

    private fun TestScope.collectEffects(viewModel: LoginViewModel): List<LoginSideEffect> {
        val effects = mutableListOf<LoginSideEffect>()
        backgroundScope.launch { viewModel.sideEffect.toList(effects) }
        return effects
    }

    private fun LoginViewModel.logIn(provider: SocialProvider) {
        processIntent(LoginIntent.SocialLoginClicked(provider))
        processIntent(LoginIntent.SocialLoginFinished(SocialLoginOutcome.Success(ID_TOKEN)))
    }

    private fun LoginViewModel.pressEveryChoice() {
        SocialProvider.entries.forEach { processIntent(LoginIntent.SocialLoginClicked(it)) }
        processIntent(LoginIntent.BrowseClicked)
    }

    private companion object {
        const val ID_TOKEN = "id-token"
        const val PROGRESS_DELAY_MILLIS = 1_000L
        val GUEST = SessionState.Active(type = SessionType.GUEST, id = "session-guest")
        val MEMBER = SessionState.Active(type = SessionType.MEMBER, id = "session-member")
    }

    /** 실제 계약처럼 로그인에 성공해야 회원이 되고, 회원에게 다시 로그인하면 던진다. */
    private class FakeSessionRepository(
        private var endReason: SessionEndReason? = null,
        state: SessionState = SessionState.None,
        private val onLogin: suspend () -> Unit = {},
        private val onStart: suspend () -> Unit = {},
    ) : SessionRepository {
        private val session = MutableStateFlow(state)

        val loginRequests = mutableListOf<SocialCredential>()

        var startCount: Int = 0
            private set

        var consumeCount: Int = 0
            private set

        override suspend fun startGuestSession() {
            startCount++
            onStart()
        }

        override fun observeState(): Flow<SessionState> = session

        override suspend fun currentState(): SessionState = session.value

        override suspend fun resumeLegacySession(): Unit = error("unused")

        override suspend fun login(credential: SocialCredential) {
            check(session.value != MEMBER)
            loginRequests += credential
            onLogin()
            session.value = MEMBER
        }

        override suspend fun logout(): Unit = error("unused")

        override suspend fun withdraw(): Unit = error("unused")

        override suspend fun consumeEndReason(): SessionEndReason? {
            consumeCount++
            return endReason.also { endReason = null }
        }
    }

    /** 서버 user id는 세션을 따라간다. 비회원과 회원의 id가 달라 비회원의 로그인은 언제나 기존 계정으로의 로그인이다. */
    private class FakeProfileRepository(
        private val sessionRepository: SessionRepository,
        private val profile: Profile? = Profile(nickname = "민호", avatar = ProfileAvatar.Person3),
        private val onRefresh: suspend () -> Unit = {},
    ) : ProfileRepository {
        private val cached = MutableStateFlow<Profile?>(null)

        var refreshCount: Int = 0
            private set

        override fun observeProfile(): Flow<Profile?> = cached

        override suspend fun refreshProfile() {
            refreshCount++
            onRefresh()
            cached.value = profile
        }

        override suspend fun registerProfile(profile: Profile): Unit = error("unused")

        override suspend fun updateProfile(profile: Profile): Unit = error("unused")

        override suspend fun currentUserId(): String? =
            (sessionRepository.currentState() as? SessionState.Active)?.type?.name
    }

    private class FakeAccountRepository(
        private val onLink: suspend () -> LinkLoginMethodResult = { error("unused") },
    ) : AccountRepository {
        val linkRequests = mutableListOf<SocialCredential>()

        override suspend fun link(credential: SocialCredential): LinkLoginMethodResult {
            linkRequests += credential
            return onLink()
        }

        override suspend fun getLoginMethods(): List<LoginMethod> = error("unused")

        override suspend fun unlink(method: LoginMethod): Unit = error("unused")
    }

    private class FakeOnboardingProgressRepository : OnboardingProgressRepository {
        override suspend fun markCompleted() = Unit

        override suspend fun getProgress(): OnboardingProgress = error("unused")

        override suspend fun setCurrentStep(step: OnboardingStep): Unit = error("unused")

        override suspend fun setCreatedRoomId(roomId: String): Unit = error("unused")

        override suspend fun setInvitedRoomId(roomId: String): Unit = error("unused")

        override suspend fun reset(): Unit = error("unused")
    }
}
