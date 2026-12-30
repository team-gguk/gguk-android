package team.mino.feature.login.auth

import android.app.Activity
import android.util.Log
import kotlinx.coroutines.CancellationException
import team.mino.core.common.ui.component.login.SocialProvider
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject

/** 소셜 로그인 SDK에서 서버에 넘길 ID 토큰을 받는다. SDK의 실패는 예외가 아니라 [SocialLoginOutcome]으로 돌려준다. */
internal interface SocialLoginClient {
    suspend fun requestIdToken(
        activity: Activity,
        provider: SocialProvider,
    ): SocialLoginOutcome
}

internal sealed interface SocialLoginOutcome {
    data class Success(
        val idToken: String,
    ) : SocialLoginOutcome {
        /** 로그나 오류 기록에 [idToken]이 남지 않게 가린다. */
        override fun toString(): String = "Success(idToken=***)"
    }

    /** 사용자가 인증을 스스로 그만뒀다. 실패로 안내하지 않는다. */
    data object Cancelled : SocialLoginOutcome

    data class Failed(
        val isNetwork: Boolean,
    ) : SocialLoginOutcome
}

internal class SocialLoginClientImpl @Inject constructor(
    private val kakaoLoginClient: KakaoLoginClient,
    private val googleLoginClient: GoogleLoginClient,
) : SocialLoginClient {
    override suspend fun requestIdToken(
        activity: Activity,
        provider: SocialProvider,
    ): SocialLoginOutcome =
        try {
            when (provider) {
                SocialProvider.Kakao -> kakaoLoginClient.requestIdToken(activity)
                SocialProvider.Google -> googleLoginClient.requestIdToken(activity)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // SDK가 던지는 예외의 종류는 문서로 약속돼 있지 않다. 어떤 것이든 앱을 죽이지 않고 로그인 실패로 끝낸다.
            // (`docs/adr/2026-12-29-social-login-broad-catch-exception.md`).
            val isNetwork = e.isNetworkFailure()
            // 운영 앱은 WARN부터 Crashlytics에 남긴다. 키·서명 설정 오류만 보이도록 연결 실패는 남기지 않는다.
            Timber.log(if (isNetwork) Log.INFO else Log.WARN, e, "$provider 로그인 실패")
            SocialLoginOutcome.Failed(isNetwork = isNetwork)
        }

    private fun Throwable.isNetworkFailure(): Boolean =
        GoogleLoginClient.isNetworkFailure(this) || generateSequence(this) { it.cause }.any { it is IOException }
}
