package team.mino.core.data.datasource

import team.mino.core.data.network.dto.request.LinkIdentityRequest
import team.mino.core.data.network.dto.response.IdentityResponse
import team.mino.core.data.network.dto.response.LinkIdentityResult

/** 로그인 수단의 원격 출처. 계약은 `docs/specs/account-management/contracts/identities-api.md`가 소유한다. */
internal interface AccountRemoteDataSource {
    /** 연결된 수단. 프로필 등록 전이면 빈 목록이다. */
    suspend fun getIdentities(): List<IdentityResponse>

    suspend fun linkIdentity(request: LinkIdentityRequest): LinkIdentityResult

    /** 이미 해제된 수단이면 성공으로 본다. */
    suspend fun unlinkIdentity(provider: String)
}
