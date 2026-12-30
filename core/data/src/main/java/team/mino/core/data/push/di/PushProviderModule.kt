package team.mino.core.data.push.di

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import team.mino.core.data.push.AppVersionProvider
import team.mino.core.data.push.PushTokenProvider
import team.mino.core.data.push.PushTokenProviderImpl
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class PushProviderModule {
    @Binds
    @Singleton
    abstract fun bindPushTokenProvider(impl: PushTokenProviderImpl): PushTokenProvider

    companion object {
        /** 라이브러리의 `BuildConfig`에는 앱 버전이 없어 설치된 패키지에서 읽는다(`docs/specs/push-notification/research.md` R-024). */
        @Provides
        @Singleton
        fun provideAppVersionProvider(
            @ApplicationContext context: Context,
        ): AppVersionProvider =
            AppVersionProvider { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
    }
}
