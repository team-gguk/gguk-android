package team.mino.core.data.repository

import team.mino.core.data.datasource.ProfileLocalDataSource
import team.mino.core.data.datasource.UserRemoteDataSource
import team.mino.core.domain.repository.ProfileRegistrationRepository
import javax.inject.Inject

internal class ProfileRegistrationRepositoryImpl @Inject constructor(
    private val userRemoteDataSource: UserRemoteDataSource,
    private val profileLocalDataSource: ProfileLocalDataSource,
) : ProfileRegistrationRepository {
    /**
     * **미등록이면 프로필 캐시를 비운다.** 서버에 프로필이 없으면 캐시에 남은 값은 맞지 않는 값이다. 남겨 두면
     * `ProfileRepository.observeProfile()`을 구독하는 화면이 서버에 없는 프로필을 보여 준다.
     *
     * 등록된 경우에는 캐시를 건드리지 않는다 — 값을 채우는 것은 `ProfileRepository.refreshProfile()`의 몫이고,
     * 이 판정은 값을 다루지 않는다.
     */
    override suspend fun isRegistered(): Boolean {
        val registered = userRemoteDataSource.isRegistered()
        if (!registered) profileLocalDataSource.clearProfile()
        return registered
    }
}
