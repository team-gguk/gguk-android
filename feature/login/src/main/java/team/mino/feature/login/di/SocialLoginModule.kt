package team.mino.feature.login.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import team.mino.feature.login.auth.SocialLoginClient
import team.mino.feature.login.auth.SocialLoginClientImpl

@Module
@InstallIn(SingletonComponent::class)
internal abstract class SocialLoginModule {
    @Binds
    abstract fun bindSocialLoginClient(impl: SocialLoginClientImpl): SocialLoginClient
}
