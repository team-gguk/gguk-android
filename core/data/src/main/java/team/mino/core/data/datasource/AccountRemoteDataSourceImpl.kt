package team.mino.core.data.datasource

import team.mino.core.data.network.dto.request.LinkIdentityRequest
import team.mino.core.data.network.dto.response.IdentityResponse
import team.mino.core.data.network.dto.response.LinkIdentityResult
import team.mino.core.data.network.service.UserApiService
import javax.inject.Inject

internal class AccountRemoteDataSourceImpl @Inject constructor(
    private val service: UserApiService,
) : AccountRemoteDataSource {
    override suspend fun getIdentities(): List<IdentityResponse> = service.getMe()?.identities.orEmpty()

    override suspend fun linkIdentity(request: LinkIdentityRequest): LinkIdentityResult = service.linkIdentity(request)

    override suspend fun unlinkIdentity(provider: String) = service.unlinkIdentity(provider)
}
