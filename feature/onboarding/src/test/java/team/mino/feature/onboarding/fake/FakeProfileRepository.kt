package team.mino.feature.onboarding.fake

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import team.mino.core.domain.model.Profile
import team.mino.core.domain.repository.ProfileRepository

/** `ConfirmLoginProfileUseCase`에 물리는 [ProfileRepository] 테스트 더블. 확인할 때 [serverProfile]이 캐시로 내려온다. */
internal class FakeProfileRepository : ProfileRepository {
    private val cached = MutableStateFlow<Profile?>(null)

    /** 지금 계정의 서버 프로필. 없으면 `null`이다. */
    var serverProfile: Profile? = null

    override fun observeProfile(): Flow<Profile?> = cached

    override suspend fun refreshProfile() {
        cached.value = serverProfile
    }

    override suspend fun registerProfile(profile: Profile): Unit = error("unused")

    override suspend fun updateProfile(profile: Profile): Unit = error("unused")

    override suspend fun currentUserId(): String? = error("unused")
}
