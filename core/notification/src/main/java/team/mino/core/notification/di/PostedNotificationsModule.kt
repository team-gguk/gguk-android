package team.mino.core.notification.di

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import team.mino.core.notification.PostedNotifications
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object PostedNotificationsModule {
    @Provides
    @Singleton
    fun providePostedNotifications(
        @ApplicationContext context: Context,
    ): PostedNotifications = PostedNotifications { NotificationManagerCompat.from(context).cancelAll() }
}
