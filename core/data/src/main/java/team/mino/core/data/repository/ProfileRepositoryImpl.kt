package team.mino.core.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import team.mino.core.data.datasource.ProfileLocalDataSource
import team.mino.core.data.datasource.UserRemoteDataSource
import team.mino.core.data.network.dto.response.ProfileResponse
import team.mino.core.data.repository.mapper.toDomain
import team.mino.core.data.repository.mapper.toEntry
import team.mino.core.data.repository.mapper.toRequest
import team.mino.core.domain.model.Profile
import team.mino.core.domain.repository.ProfileRepository
import javax.inject.Inject

/**
 * 원격이 원천이고 로컬은 그 응답의 캐시다
 * (`docs/specs/profile/contracts/profile-repository-contract.md` §저장의 불변식 · research.md R-036).
 *
 * 변환의 경계가 여기다 — DTO(`ProfileResponse`·`ProfileEntry`)는 이 클래스 밖으로 나가지 않는다
 * (`core/data/README.md` §5·§6 · research.md R-042).
 *
 * 예외를 잡지 않는다. 네트워크·HTTP 실패는 `MinoDomainException`으로 그대로 올라가고 소비는 ViewModel의
 * `runCatchingDomain`이 한다(에러 처리 규약 §3).
 */
internal class ProfileRepositoryImpl @Inject constructor(
    private val remoteDataSource: UserRemoteDataSource,
    private val localDataSource: ProfileLocalDataSource,
) : ProfileRepository {
    override fun observeProfile(): Flow<Profile?> = localDataSource.observeProfile().map { it?.toDomain() }

    /**
     * 미등록(`null`)은 실패가 아니다 — 캐시를 비우고 정상 종료한다. 조회가 실패하면 캐시를 그대로 두고 예외를
     * 전파한다. 네트워크가 끊겼다고 캐시를 비우면 오프라인에서 프리필이 사라진다.
     */
    override suspend fun refreshProfile() {
        val response = remoteDataSource.getMe()
        if (response == null) {
            localDataSource.clearProfile()
        } else {
            cache(response)
        }
    }

    /**
     * `null`은 이미 등록되어 있다는 답이다. 앞선 등록이 서버에 반영됐는데 응답을 받지 못한 재시도이므로, 지금 입력한
     * 값으로 수정해 마친다(research.md R-058).
     */
    override suspend fun registerProfile(profile: Profile) {
        val request = profile.toRequest()
        cache(remoteDataSource.register(request) ?: remoteDataSource.updateMe(request))
    }

    override suspend fun updateProfile(profile: Profile) {
        cache(remoteDataSource.updateMe(profile.toRequest()))
    }

    override suspend fun currentUserId(): String? = remoteDataSource.getMe()?.id

    /** 원격이 성공한 뒤에만 부른다. 보낸 값이 아니라 응답의 값을 쓴다. */
    private suspend fun cache(response: ProfileResponse) {
        localDataSource.saveProfile(response.toDomain().toEntry())
    }
}
