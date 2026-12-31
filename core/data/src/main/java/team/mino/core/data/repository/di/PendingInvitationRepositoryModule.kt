package team.mino.core.data.repository.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import team.mino.core.data.repository.PendingInvitationRepositoryImpl
import team.mino.core.domain.repository.PendingInvitationRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class PendingInvitationRepositoryModule {
    @Binds
    @Singleton
    abstract fun bindPendingInvitationRepository(impl: PendingInvitationRepositoryImpl): PendingInvitationRepository
}
