package team.mino.core.data.auth.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import team.mino.core.data.auth.LegacyAuthProvider
import team.mino.core.data.auth.LegacyAuthProviderImpl
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class AuthProviderModule {
    @Binds
    @Singleton
    abstract fun bindLegacyAuthProvider(impl: LegacyAuthProviderImpl): LegacyAuthProvider
}
