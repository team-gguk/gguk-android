package team.mino.core.data.datasource

import team.mino.core.data.network.dto.request.ProfileRequest
import team.mino.core.data.network.dto.response.ProfileResponse
import team.mino.core.data.network.service.UserApiService
import team.mino.core.errorhandling.MinoDomainException
import javax.inject.Inject

/**
 * `user` 태그 출처를 부른다. 여기서 바꾸는 실패는 상태 코드만으로 뜻이 정해지는 [register]의 `409` 하나다.
 * 본문의 `errorCode`를 읽어야 하는 판정은 [UserApiService]가 끝내므로, Ktor 타입도 `errorCode` 문자열도
 * 이 파일에 나타나지 않는다(`core/data/README.md` §4).
 */
internal class UserRemoteDataSourceImpl @Inject constructor(
    private val service: UserApiService,
) : UserRemoteDataSource {
    override suspend fun isRegistered(): Boolean = service.hasProfile()

    override suspend fun getMe(): ProfileResponse? = service.getMe()

    override suspend fun register(request: ProfileRequest): ProfileResponse? =
        try {
            service.register(request)
        } catch (failure: MinoDomainException.Http) {
            if (failure.code != HTTP_CONFLICT) throw failure
            null
        }

    override suspend fun updateMe(request: ProfileRequest): ProfileResponse = service.updateMe(request)

    override suspend fun putPushToken(
        token: String,
        platform: String,
    ) = service.putPushToken(token, platform)

    private companion object {
        const val HTTP_CONFLICT = 409
    }
}
