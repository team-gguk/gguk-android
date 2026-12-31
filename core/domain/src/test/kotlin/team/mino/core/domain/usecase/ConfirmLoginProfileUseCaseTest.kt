package team.mino.core.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import team.mino.core.domain.model.OnboardingProgress
import team.mino.core.domain.model.OnboardingStep
import team.mino.core.domain.model.Profile
import team.mino.core.domain.model.ProfileAvatar
import team.mino.core.domain.repository.OnboardingProgressRepository
import team.mino.core.domain.repository.ProfileRepository
import java.io.IOException

/** 로그인 직후의 프로필 확인과 온보딩 완료 기록을 고정한다(`docs/specs/login/research.md` R-005). */
class ConfirmLoginProfileUseCaseTest {
    private val profileRepository = FakeConfirmProfileRepository()
    private val onboardingProgressRepository = FakeConfirmOnboardingProgressRepository()
    private val confirmLoginProfile =
        ConfirmLoginProfileUseCase(
            profileRepository = profileRepository,
            onboardingProgressRepository = onboardingProgressRepository,
        )

    @Test
    fun `FR-003 FR-022 서버에 프로필이 있으면 true를 돌려주고 온보딩 완료를 기록한다`() =
        runTest {
            profileRepository.cached.value = null
            profileRepository.remote = profile

            assertTrue(confirmLoginProfile())
            assertEquals(1, onboardingProgressRepository.markCompletedCount)
        }

    @Test
    fun `FR-003 서버에 프로필이 없으면 캐시가 남아 있어도 false를 돌려주고 완료를 기록하지 않는다`() =
        runTest {
            profileRepository.cached.value = profile
            profileRepository.remote = null

            assertFalse(confirmLoginProfile())
            assertEquals(0, onboardingProgressRepository.markCompletedCount)
        }

    @Test
    fun `FR-008 프로필을 확인하지 못하면 없는 것으로 다루지 않고 실패를 그대로 전파한다`() =
        runTest {
            val failure = IOException("프로필 확인 실패")
            profileRepository.cached.value = profile
            profileRepository.refreshFailure = failure
            var thrown: Throwable? = null

            try {
                confirmLoginProfile()
            } catch (e: Throwable) {
                thrown = e
            }

            assertSame(failure, thrown)
            assertEquals(0, onboardingProgressRepository.markCompletedCount)
        }

    private companion object {
        val profile = Profile(nickname = "민호", avatar = ProfileAvatar.Person3)
    }
}

/** [refreshProfile]을 불러야 [remote]가 [cached]에 반영된다. */
private class FakeConfirmProfileRepository : ProfileRepository {
    val cached = MutableStateFlow<Profile?>(null)
    var remote: Profile? = null
    var refreshFailure: Throwable? = null

    override fun observeProfile(): Flow<Profile?> = cached

    override suspend fun refreshProfile() {
        refreshFailure?.let { throw it }
        cached.value = remote
    }

    override suspend fun registerProfile(profile: Profile) = error("not used in this test")

    override suspend fun updateProfile(profile: Profile) = error("not used in this test")

    override suspend fun currentUserId(): String? = error("not used in this test")
}

private class FakeConfirmOnboardingProgressRepository : OnboardingProgressRepository {
    var markCompletedCount = 0

    override suspend fun markCompleted() {
        markCompletedCount++
    }

    override suspend fun getProgress(): OnboardingProgress = error("not used in this test")

    override suspend fun setCurrentStep(step: OnboardingStep) = error("not used in this test")

    override suspend fun setCreatedRoomId(roomId: String) = error("not used in this test")

    override suspend fun setInvitedRoomId(roomId: String) = error("not used in this test")

    override suspend fun reset() = error("not used in this test")
}
