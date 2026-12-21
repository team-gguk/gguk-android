package team.mino.feature.login.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityRetainedComponent
import dagger.hilt.android.scopes.ActivityRetainedScoped
import team.mino.core.navigation.activity.launcher.LoginLauncher

@Module
@InstallIn(ActivityRetainedComponent::class)
internal abstract class LoginNavigationModule {
    @Binds
    @ActivityRetainedScoped
    abstract fun bindLoginLauncher(impl: LoginLauncherImpl): LoginLauncher
}
