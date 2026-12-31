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
import team.mino.core.navigation.activity.launcher.ProfileLauncher

/** 회원 여부, 로그인 결과, 프로필 저장 결과의 처리만 판정한다. 권한과 프로필 조회는 대상이 아니다. */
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

            assertEquals(
                MyPageSideEffect.ShowSignedIn(SocialProvider.Google, LoginAccountKind.EXISTING),
                viewModel.sideEffect.first(),
            )
        }

    @Test
    fun `로그인 수단이 없으면 회원 여부만 맞추고 안내하지 않는다`() =
        runTest {
            val viewModel = createViewModel()
            sessionRepository.state.value = MEMBER_SESSION

            viewModel.processIntent(MyPageIntent.OnLoggedIn(provider = null, LoginAccountKind.UNKNOWN))

            assertTrue(viewModel.state.value.isMember)
            assertNull(withTimeoutOrNull(1_000) { viewModel.sideEffect.first() })
        }

    /** profile spec TS-010·UX-009. 결과를 받은 뒤 화면이 다시 보이며 프로필을 재조회해도 안내는 늘지 않는다. */
    @Test
    fun `프로필을 저장하고 돌아오면 완료를 한 번만 안내한다`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.processIntent(MyPageIntent.OnProfileSaved)
            viewModel.processIntent(MyPageIntent.OnScreenResumed)

            assertEquals(MyPageSideEffect.ShowProfileSaved, viewModel.sideEffect.first())
            assertNull(withTimeoutOrNull(1_000) { viewModel.sideEffect.first() })
        }

    private fun createViewModel() =
        MyPageViewModel(
            profileRepository = StubProfileRepository,
            permissionRepository = StubPermissionRepository,
            appSettingsRepository = StubAppSettingsRepository,
            registerPushToken = RegisterPushTokenUseCase(StubPushRegistrationRepository),
            sessionRepository = sessionRepository,
            loginLauncher = StubLoginLauncher,
            profileLauncher = StubProfileLauncher,
        )

    private object StubProfileRepository : ProfileRepository {
        override fun observeProfile(): Flow<Profile?> = flowOf(null)

        override suspend fun refreshProfile() = Unit

        override suspend fun registerProfile(profile: Profile) = Unit

        override suspend fun updateProfile(profile: Profile) = Unit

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

    private object StubProfileLauncher : ProfileLauncher {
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
