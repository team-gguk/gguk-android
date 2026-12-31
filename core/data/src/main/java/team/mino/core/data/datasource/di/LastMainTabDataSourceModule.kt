package team.mino.core.data.datasource.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import team.mino.core.data.datasource.LastMainTabLocalDataSource
import team.mino.core.data.datasource.LastMainTabLocalDataSourceImpl
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class LastMainTabDataSourceModule {
    @Binds
    @Singleton
    abstract fun bindLastMainTabLocalDataSource(impl: LastMainTabLocalDataSourceImpl): LastMainTabLocalDataSource
}
