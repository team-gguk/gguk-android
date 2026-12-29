package team.mino.feature.login.auth

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import team.mino.feature.login.BuildConfig
import javax.inject.Inject

/** 취소가 아닌 실패는 SDK의 예외를 그대로 던진다. [SocialLoginClientImpl]이 결과로 바꾼다. */
internal class GoogleLoginClient @Inject constructor() {
    suspend fun requestIdToken(activity: Activity): SocialLoginOutcome {
        if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isEmpty()) return SocialLoginOutcome.Failed(isNetwork = false)

        val request =
            GetCredentialRequest
                .Builder()
                .addCredentialOption(GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build())
                .build()
        val credential =
            try {
                CredentialManager.create(activity).getCredential(activity, request).credential
            } catch (_: GetCredentialCancellationException) {
                return SocialLoginOutcome.Cancelled
            }

        return if (
            credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            SocialLoginOutcome.Success(GoogleIdTokenCredential.createFrom(credential.data).idToken)
        } else {
            SocialLoginOutcome.Failed(isNetwork = false)
        }
    }

    companion object {
        /** Play 서비스는 연결 오류를 IOException이 아니라 다시 시도할 수 있는 중단으로 알린다. */
        fun isNetworkFailure(error: Throwable): Boolean = error is GetCredentialInterruptedException
    }
}
