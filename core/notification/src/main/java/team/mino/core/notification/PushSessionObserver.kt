package team.mino.core.notification

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch
import team.mino.core.domain.model.SessionState
import team.mino.core.domain.repository.ProfileRepository
import team.mino.core.domain.repository.PushRegistrationRepository
import team.mino.core.domain.repository.SessionRepository
import team.mino.core.domain.usecase.RegisterPushTokenUseCase
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

/**
 * 세션과 프로필의 변화를 지켜보다가 둘 다 갖춰지면 푸시 토큰을 등록한다. 온보딩의 첫 프로필 저장과 로그인이
 * 여기에 걸린다. 세션이 끝나면 떠 있는 알림을 지우고 쓰던 토큰을 버린다
 * (`docs/specs/push-notification/research.md` R-017).
 */
@Singleton
class PushSessionObserver @Inject internal constructor(
    private val sessionRepository: SessionRepository,
    private val profileRepository: ProfileRepository,
    private val registerPushToken: RegisterPushTokenUseCase,
    private val pushRegistrationRepository: PushRegistrationRepository,
    private val postedNotifications: PostedNotifications,
) {
    /** 프로세스가 시작할 때 한 번만 부른다. */
    fun start() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

        cleanUpOnSessionEnd(scope)
        registerOnSessionAndProfile(scope)
    }

    /** 첫 값이 `None`이어도 정리한다. 정리하기 전에 앱이 죽은 경우를 다음 실행이 메운다. */
    private fun cleanUpOnSessionEnd(scope: CoroutineScope) {
        sessionRepository
            .observeState()
            .retryOnReadFailure()
            .distinctUntilChanged()
            .onEach { state ->
                if (state == SessionState.None) {
                    postedNotifications.cancelAll()
                    // 버리기가 오래 걸려도 다음 변화를 받도록 별개 작업으로 띄운다.
                    scope.launch { pushRegistrationRepository.discardToken() }
                }
            }.launchIn(scope)
    }

    private fun registerOnSessionAndProfile(scope: CoroutineScope) {
        combine(sessionRepository.observeState(), profileRepository.observeProfile()) { state, profile ->
            RegistrationKey(sessionId = (state as? SessionState.Active)?.id, hasProfile = profile != null)
        }.retryOnReadFailure()
            // 아래 둘은 다시 구독하는 연산자 뒤에 둔다. 앞에 두면 다시 구독할 때마다 첫 값을 건너뛰어 그 사이의 변화를 놓친다.
            .distinctUntilChanged()
            // 앱 시작의 등록은 스플래시가 한다. 알림을 받아 프로세스만 깨어난 때에는 등록하지 않는다.
            .drop(1)
            .onEach { key ->
                // 등록이 오래 걸려도 다음 변화를 받도록 별개 작업으로 띄운다.
                if (key.sessionId != null && key.hasProfile) scope.launch { registerPushToken() }
            }.launchIn(scope)
    }

    /** 저장소를 읽지 못한 것만 다시 시도한다. 나머지는 버그이므로 전파한다. */
    private fun <T> Flow<T>.retryOnReadFailure(): Flow<T> =
        retryWhen { cause, _ ->
            if (cause !is IOException) return@retryWhen false
            delay(RETRY_INTERVAL)
            true
        }

    private data class RegistrationKey(
        val sessionId: String?,
        val hasProfile: Boolean,
    )

    private companion object {
        val RETRY_INTERVAL = 3.seconds
    }
}
