package team.mino.session

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.update
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.navigation.deeplink.EXTRA_SPLASH_SKIP_MINIMUM_EXPOSURE
import team.mino.core.navigation.deeplink.SplashDeepLinkIntentFactory
import team.mino.core.navigation.entry.SessionFreeActivity
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

/**
 * 세션이 없는데 세션이 필요한 화면이 보이면 태스크를 비우고 스플래시를 연다.
 *
 * 세션이 끝난 순간의 이벤트가 아니라 상태와 보이는 화면으로 판정한다. 그래서 백그라운드에서 끝난 세션도
 * 다음에 화면이 보일 때 걸리고, 최근 앱에서 복원된 화면도 걸린다
 * (docs/specs/anonymous-auth-session/research.md R-023).
 *
 * 모든 상태는 메인 스레드에서만 읽고 쓴다.
 */
@Singleton
class SessionGuard @Inject constructor(
    private val sessionRepository: SessionRepository,
    private val splashIntentFactory: SplashDeepLinkIntentFactory,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** 지금 보이는(STARTED 이상) 화면 가운데 세션이 필요한 것. */
    private val visibleActivities = MutableStateFlow<Set<Activity>>(emptySet())

    /** 스플래시를 열었고 아직 화면에 나타나지 않았다. 그동안은 다시 열지 않는다. */
    private var isOpeningSplash = false

    fun start(application: Application) {
        application.registerActivityLifecycleCallbacks(VisibilityTracker())

        combine(sessionRepository.observeState(), visibleActivities) { state, activities ->
            activities.lastOrNull().takeIf { state !is SessionState.Active }
        }.onEach { activity -> if (activity != null) openSplashIfSessionMissing(activity) }
            .retryWhen { cause, _ ->
                // 세션 저장소를 읽지 못한 것만 다시 시도한다. 나머지는 버그이므로 전파한다.
                if (cause !is IOException) return@retryWhen false
                Timber.w(cause, "세션 저장소를 읽지 못해 다시 지켜본다")
                delay(RETRY_INTERVAL)
                true
            }.launchIn(scope)
    }

    private suspend fun openSplashIfSessionMissing(activity: Activity) {
        // 로그인 직후에는 관찰한 상태가 저장된 상태보다 늦을 수 있어 열기 직전에 다시 읽는다.
        if (sessionRepository.currentState() is SessionState.Active) return
        // 읽는 동안 화면이 가려졌으면 다음에 보일 때 판정한다.
        if (isOpeningSplash || activity.isFinishing || activity !in visibleActivities.value) return

        val intent =
            splashIntentFactory
                .create(activity)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra(EXTRA_SPLASH_SKIP_MINIMUM_EXPOSURE, true)
        activity.startActivity(intent)

        isOpeningSplash = true
        // 곧 사라질 화면들이다. 스플래시가 뜬 뒤에도 잠시 남아 있으므로 판정 대상에서 뺀다.
        // 스플래시가 열리지 못해 남더라도 다시 보일 때 onActivityStarted가 되돌려 놓는다.
        visibleActivities.value = emptySet()
    }

    private inner class VisibilityTracker : Application.ActivityLifecycleCallbacks {
        override fun onActivityStarted(activity: Activity) {
            if (activity is SessionFreeActivity) {
                // 여는 사이 구성 변경으로 다시 만들어진 화면도 태스크와 함께 사라지므로 함께 뺀다.
                if (isOpeningSplash) visibleActivities.value = emptySet()
                isOpeningSplash = false
            } else if (activity.isOwn()) {
                visibleActivities.update { it + activity }
            }
        }

        override fun onActivityStopped(activity: Activity) {
            visibleActivities.update { it - activity }
            // 스플래시가 뜨지 않은 채 화면이 가려졌다면 열기에 실패한 것이다. 다음 표시 때 다시 열게 한다.
            if (activity.isOwn() && !activity.isChangingConfigurations) isOpeningSplash = false
        }

        override fun onActivityCreated(
            activity: Activity,
            savedInstanceState: Bundle?,
        ) = Unit

        override fun onActivityResumed(activity: Activity) = Unit

        override fun onActivityPaused(activity: Activity) = Unit

        override fun onActivitySaveInstanceState(
            activity: Activity,
            outState: Bundle,
        ) = Unit

        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    /**
     * 외부 SDK가 띄운 Activity(로그인·지도 등)를 가려낸다. Activity 이름은 매니페스트에 있어 난독화되지 않는다.
     * applicationId(`com.mino.gguk`)가 아니라 코드의 패키지로 본다.
     */
    private fun Activity.isOwn(): Boolean = javaClass.name.startsWith(OWN_PACKAGE_PREFIX)

    private companion object {
        const val OWN_PACKAGE_PREFIX = "team.mino."
        val RETRY_INTERVAL = 3.seconds
    }
}
