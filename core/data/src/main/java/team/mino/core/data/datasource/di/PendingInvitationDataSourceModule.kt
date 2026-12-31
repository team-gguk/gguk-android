package team.mino.core.data.datasource.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import team.mino.core.data.datasource.PendingInvitationLocalDataSource
import team.mino.core.data.datasource.PendingInvitationLocalDataSourceImpl
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class PendingInvitationDataSourceModule {
    @Binds
    @Singleton
    abstract fun bindPendingInvitationLocalDataSource(
        impl: PendingInvitationLocalDataSourceImpl,
    ): PendingInvitationLocalDataSource
}
