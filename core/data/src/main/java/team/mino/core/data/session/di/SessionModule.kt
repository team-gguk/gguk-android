package team.mino.core.data.session.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import team.mino.core.data.session.SessionManager
import team.mino.core.data.session.SessionStore
import team.mino.core.data.session.SessionStoreImpl
import team.mino.core.data.session.SessionTokenProvider
import java.io.File
import javax.inject.Qualifier
import javax.inject.Singleton

/** 세션 전용 DataStore. 한정자 없는 공유 DataStore(`mino_preferences`)와 구분한다. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class SessionDataStore

@Module
@InstallIn(SingletonComponent::class)
internal abstract class SessionModule {
    @Binds
    @Singleton
    abstract fun bindSessionStore(impl: SessionStoreImpl): SessionStore

    @Binds
    @Singleton
    abstract fun bindSessionTokenProvider(impl: SessionManager): SessionTokenProvider

    companion object {
        // 토큰이 백업과 기기 이전에 실리지 않도록 시스템이 제외하는 noBackupFilesDir에 둔다.
        // 같은 파일의 DataStore가 둘이면 IllegalStateException이 나므로 반드시 @Singleton이어야 한다.
        @Provides
        @Singleton
        @SessionDataStore
        fun provideSessionDataStore(
            @ApplicationContext context: Context,
        ): DataStore<Preferences> =
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                produceFile = { File(context.noBackupFilesDir, "mino_session.preferences_pb") },
            )
    }
}
