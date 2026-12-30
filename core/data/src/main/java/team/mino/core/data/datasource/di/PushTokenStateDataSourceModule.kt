package team.mino.core.data.datasource.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import team.mino.core.data.datasource.PushTokenStateLocalDataSource
import team.mino.core.data.datasource.PushTokenStateLocalDataSourceImpl
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class PushTokenStateDataSourceModule {
    @Binds
    @Singleton
    abstract fun bindPushTokenStateLocalDataSource(
        impl: PushTokenStateLocalDataSourceImpl,
    ): PushTokenStateLocalDataSource
}
