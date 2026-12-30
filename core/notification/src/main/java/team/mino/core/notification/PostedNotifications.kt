package team.mino.core.notification

/** 이 앱이 시스템에 띄워 둔 알림. [PushSessionObserver]를 Android 없이 테스트하려고 나눈다. */
internal fun interface PostedNotifications {
    fun cancelAll()
}
