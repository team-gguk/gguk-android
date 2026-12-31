package team.mino.core.data.repository

import team.mino.core.data.datasource.LastMainTabLocalDataSource
import team.mino.core.domain.repository.LastMainTabRepository
import javax.inject.Inject

internal class LastMainTabRepositoryImpl @Inject constructor(
    private val localDataSource: LastMainTabLocalDataSource,
) : LastMainTabRepository {
    override suspend fun getLastTab(): String? = localDataSource.getLastTab()

    override suspend fun setLastTab(tab: String) = localDataSource.setLastTab(tab)
}
