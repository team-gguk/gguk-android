package team.mino.feature.mypage.main.vm

import android.app.Activity
import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.domain.model.LoginAccountKind
import team.mino.core.domain.model.PermissionType
import team.mino.core.domain.model.Profile
import team.mino.core.domain.model.SessionEndReason
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.model.SessionType
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.repository.AppSettingsRepository
import team.mino.core.domain.repository.PermissionRepository
import team.mino.core.domain.repository.ProfileRepository
import team.mino.core.domain.repository.PushRegistrationRepository
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.domain.usecase.RegisterPushTokenUseCase
import team.mino.core.navigation.activity.launcher.LoginLauncher

/** 회원 여부와 로그인·로그아웃 결과의 처리만 판정한다. 권한·프로필 흐름은 대상이 아니다. */
@OptIn(ExperimentalCoroutinesApi::class)
class MyPageViewModelTest {
    private val sessionRepository = FakeSessionRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `회원 여부는 세션 상태를 따른다`() =
        runTest {
            val viewModel = createViewModel()
            assertFalse(viewModel.state.value.isMember)

            sessionRepository.state.value = MEMBER_SESSION
            assertTrue(viewModel.state.value.isMember)

            sessionRepository.state.value = SessionState.None
            assertFalse(viewModel.state.value.isMember)
        }

    @Test
    fun `로그인 버튼을 누르면 로그인을 연다`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.processIntent(MyPageIntent.OnLoginClick)

            assertEquals(MyPageSideEffect.NavigateToLogin, viewModel.sideEffect.first())
        }

    /** login spec TS-023·UX-005. */
    @Test
    fun `로그인하고 돌아오면 수단과 계정 구분으로 완료를 안내한다`() =
        runTest {
            val viewModel = createViewModel()
            sessionRepository.state.value = MEMBER_SESSION

            viewModel.processIntent(MyPageIntent.OnLoggedIn(SocialProvider.Google, LoginAccountKind.EXISTING))

            assertEquals(SocialProvider.Google, viewModel.state.value.loginProvider)
            assertEquals(
                MyPageSideEffect.ShowSignedIn(SocialProvider.Google, LoginAccountKind.EXISTING),
                viewModel.sideEffect.first(),
            )
        }

    @Test
    fun `로그인 수단이 없으면 회원 여부만 맞추고 안내하지 않는다`() =
        runTest {
            sessionRepository.state.value = MEMBER_SESSION
            val viewModel = createViewModel()
            viewModel.processIntent(MyPageIntent.OnSignedOut)
            assertEquals(MyPageSideEffect.ShowSignedOut, viewModel.sideEffect.first())

            viewModel.processIntent(MyPageIntent.OnLoggedIn(provider = null, LoginAccountKind.UNKNOWN))

            assertTrue(viewModel.state.value.isMember)
            assertNull(withTimeoutOrNull(1_000) { viewModel.sideEffect.first() })
        }

    @Test
    fun `로그아웃 결과를 받으면 비회원이 되고 안내를 내보낸다`() =
        runTest {
            sessionRepository.state.value = MEMBER_SESSION
            val viewModel = createViewModel()

            viewModel.processIntent(MyPageIntent.OnSignedOut)

            assertFalse(viewModel.state.value.isMember)
            assertEquals(MyPageSideEffect.ShowSignedOut, viewModel.sideEffect.first())
        }

    private fun createViewModel() =
        MyPageViewModel(
            profileRepository = StubProfileRepository,
            permissionRepository = StubPermissionRepository,
            appSettingsRepository = StubAppSettingsRepository,
            registerPushToken = RegisterPushTokenUseCase(StubPushRegistrationRepository),
            sessionRepository = sessionRepository,
            loginLauncher = StubLoginLauncher,
        )

    private object StubProfileRepository : ProfileRepository {
        override fun observeProfile(): Flow<Profile?> = flowOf(null)

        override suspend fun refreshProfile() = Unit

        override suspend fun saveProfile(profile: Profile) = Unit

        override suspend fun currentUserId(): String? = null
    }

    private object StubPermissionRepository : PermissionRepository {
        override fun isNotificationPermissionGranted() = false

        override fun isLocationPermissionGranted() = false

        override suspend fun hasRequestedPermissionBefore(type: PermissionType) = false

        override suspend fun markPermissionRequested(type: PermissionType) = Unit
    }

    private object StubAppSettingsRepository : AppSettingsRepository {
        override fun observeNotificationDeliveryEnabled(): Flow<Boolean> = flowOf(false)

        override suspend fun setNotificationDeliveryEnabled(enabled: Boolean) = Unit
    }

    private object StubPushRegistrationRepository : PushRegistrationRepository {
        override suspend fun registerCurrentToken() = Unit
    }

    private class FakeSessionRepository : SessionRepository {
        val state = MutableStateFlow<SessionState>(SessionState.Active(type = SessionType.GUEST, id = "session-1"))

        override fun observeState(): Flow<SessionState> = state

        override suspend fun currentState(): SessionState = state.value

        override suspend fun startGuestSession(): Unit = error("unused")

        override suspend fun resumeLegacySession(): Unit = error("unused")

        override suspend fun login(credential: SocialCredential): Unit = error("로그인은 로그인 화면이 한다")

        override suspend fun logout(): Unit = error("unused")

        override suspend fun withdraw(): Unit = error("unused")

        override suspend fun consumeEndReason(): SessionEndReason? = error("unused")
    }

    private object StubLoginLauncher : LoginLauncher {
        override fun launch(
            activity: Activity,
            resultLauncher: ActivityResultLauncher<Intent>?,
            withFinish: Boolean,
            intentBuilder: (Intent.() -> Intent)?,
        ) = Unit
    }

    private companion object {
        val MEMBER_SESSION = SessionState.Active(type = SessionType.MEMBER, id = "session-2")
    }
}
