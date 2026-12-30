package team.mino.core.data.repository

import team.mino.core.data.datasource.AccountRemoteDataSource
import team.mino.core.data.repository.mapper.toDomain
import team.mino.core.data.repository.mapper.toLinkRequest
import team.mino.core.data.repository.mapper.toServerName
import team.mino.core.domain.model.LinkLoginMethodResult
import team.mino.core.domain.model.LoginMethod
import team.mino.core.domain.model.SocialCredential
import team.mino.core.domain.repository.AccountRepository
import javax.inject.Inject

/** 다른 기기에서 바뀔 수 있는 값이라 캐시하지 않는다(`docs/specs/account-management/research.md` R-002). */
internal class AccountRepositoryImpl @Inject constructor(
    private val remoteDataSource: AccountRemoteDataSource,
) : AccountRepository {
    override suspend fun getLoginMethods(): List<LoginMethod> = remoteDataSource.getIdentities().toDomain()

    override suspend fun link(credential: SocialCredential): LinkLoginMethodResult =
        remoteDataSource.linkIdentity(credential.toLinkRequest()).toDomain()

    override suspend fun unlink(method: LoginMethod) = remoteDataSource.unlinkIdentity(method.toServerName())
}
