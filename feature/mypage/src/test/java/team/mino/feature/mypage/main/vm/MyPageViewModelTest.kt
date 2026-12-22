package team.mino.feature.mypage.main.vm

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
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
import team.mino.core.domain.model.PermissionType
import team.mino.core.domain.model.Profile
import team.mino.core.domain.repository.AppSettingsRepository
import team.mino.core.domain.repository.PermissionRepository
import team.mino.core.domain.repository.ProfileRepository
import team.mino.core.domain.repository.PushRegistrationRepository
import team.mino.core.domain.usecase.RegisterPushTokenUseCase

/** 계정 mock 전이만 판정한다(#321). 권한·프로필 흐름은 대상이 아니다. */
@OptIn(ExperimentalCoroutinesApi::class)
class MyPageViewModelTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `소셜 로그인을 누르면 시트를 닫고 회원이 되며 안내를 내보낸다`() =
        runTest {
            val viewModel = createViewModel()

            viewModel.processIntent(MyPageIntent.OnLoginClick)
            viewModel.processIntent(MyPageIntent.OnSocialLoginClick(SocialProvider.Google))

            val state = viewModel.state.value
            assertTrue(state.isMember)
            assertFalse(state.isLoginSheetVisible)
            assertEquals(
                MyPageSideEffect.ShowSignedIn(SocialProvider.Google),
                viewModel.sideEffect.first(),
            )
        }

    @Test
    fun `로그아웃 결과를 받으면 비회원이 되고 안내를 내보낸다`() =
        runTest {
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
}
