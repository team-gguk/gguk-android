package team.mino.feature.login.auth

import android.app.Activity
import com.kakao.sdk.auth.TokenManagerProvider
import com.kakao.sdk.auth.model.OAuthToken
import com.kakao.sdk.common.model.AuthError
import com.kakao.sdk.common.model.AuthErrorCause
import com.kakao.sdk.common.model.ClientError
import com.kakao.sdk.common.model.ClientErrorCause
import com.kakao.sdk.common.model.KakaoSdkError
import com.kakao.sdk.user.UserApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import team.mino.feature.login.BuildConfig
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** 취소가 아닌 실패는 SDK의 예외를 그대로 던진다. [SocialLoginClientImpl]이 결과로 바꾼다. */
internal class KakaoLoginClient @Inject constructor() {
    suspend fun requestIdToken(activity: Activity): SocialLoginOutcome {
        if (BuildConfig.KAKAO_NATIVE_APP_KEY.isEmpty()) return SocialLoginOutcome.Failed(isNetwork = false)

        return try {
            val token = login(activity)
            // 앱이 쓰는 것은 ID 토큰뿐이라, SDK가 저장한 카카오 토큰은 기기에 남기지 않는다.
            TokenManagerProvider.instance.manager.clear()
            SocialLoginOutcome.Success(
                checkNotNull(token.idToken) { "카카오 ID 토큰이 없다. 콘솔에서 OpenID Connect가 꺼져 있는지 확인한다" },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e.isUserCancellation()) SocialLoginOutcome.Cancelled else throw e
        }
    }

    private suspend fun login(activity: Activity): OAuthToken {
        val client = UserApiClient.instance
        if (client.isKakaoTalkLoginAvailable(activity)) {
            try {
                return awaitToken { client.loginWithKakaoTalk(activity, callback = it) }
            } catch (e: KakaoSdkError) {
                // 카카오톡에 로그인돼 있지 않은 경우 등은 카카오계정으로 이어 간다.
                if (e.isUserCancellation()) throw e
            }
        }
        return awaitToken { client.loginWithKakaoAccount(activity, callback = it) }
    }

    private suspend fun awaitToken(request: ((OAuthToken?, Throwable?) -> Unit) -> Unit): OAuthToken =
        suspendCancellableCoroutine { continuation ->
            request { token, error ->
                if (!continuation.isActive) return@request
                if (token != null) {
                    continuation.resume(token)
                } else {
                    continuation.resumeWithException(error ?: IllegalStateException("카카오 SDK가 토큰도 오류도 주지 않았다"))
                }
            }
        }

    /** 인증 화면을 닫은 것과 동의 화면에서 취소를 누른 것. */
    private fun Throwable.isUserCancellation(): Boolean =
        (this is ClientError && reason == ClientErrorCause.Cancelled) ||
            (this is AuthError && reason == AuthErrorCause.AccessDenied)
}
