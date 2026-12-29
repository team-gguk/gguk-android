package team.mino.feature.login.auth

import android.content.Context
import android.util.Log
import com.kakao.sdk.common.KakaoSdk
import team.mino.feature.login.BuildConfig

/**
 * 소셜 로그인 SDK를 초기화한다.
 *
 * 인증 화면이 뜬 채 프로세스가 죽었다 살아나면 로그인 화면보다 SDK의 Activity가 먼저 열리므로
 * `Application.onCreate`에서 부른다.
 */
object SocialLoginInitializer {
    fun initialize(context: Context) {
        if (BuildConfig.KAKAO_NATIVE_APP_KEY.isEmpty()) return
        try {
            KakaoSdk.init(context, BuildConfig.KAKAO_NATIVE_APP_KEY)
        } catch (e: Exception) {
            // 초기화하지 못해도 카카오 로그인만 실패로 안내되고 앱은 열려야 한다.
            // (`docs/adr/2026-12-29-social-login-broad-catch-exception.md`).
            Log.w("SocialLoginInitializer", "카카오 SDK 초기화 실패", e)
        }
    }
}
