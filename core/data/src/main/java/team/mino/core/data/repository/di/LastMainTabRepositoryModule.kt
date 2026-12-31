package team.mino.core.data.repository.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import team.mino.core.data.repository.LastMainTabRepositoryImpl
import team.mino.core.domain.repository.LastMainTabRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class LastMainTabRepositoryModule {
    @Binds
    @Singleton
    abstract fun bindLastMainTabRepository(impl: LastMainTabRepositoryImpl): LastMainTabRepository
}
