package team.mino.core.data.repository

import team.mino.core.data.datasource.PendingInvitationLocalDataSource
import team.mino.core.domain.repository.PendingInvitationRepository
import javax.inject.Inject

internal class PendingInvitationRepositoryImpl @Inject constructor(
    private val localDataSource: PendingInvitationLocalDataSource,
) : PendingInvitationRepository {
    override suspend fun getInviteCode(): String? = localDataSource.getInviteCode()

    override suspend fun remember(inviteCode: String) = localDataSource.setInviteCode(inviteCode)

    override suspend fun forget(inviteCode: String) = localDataSource.removeInviteCodeIfSame(inviteCode)

    override suspend fun clear() = localDataSource.clear()
}
