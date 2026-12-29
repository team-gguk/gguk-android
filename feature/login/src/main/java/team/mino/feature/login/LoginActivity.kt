package team.mino.feature.login

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import dagger.hilt.android.AndroidEntryPoint
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.domain.model.LoginAccountKind
import team.mino.core.navigation.activity.launcher.EXTRA_LOGIN_ENTRY
import team.mino.core.navigation.activity.launcher.EXTRA_LOGIN_HAS_INVITE
import team.mino.core.navigation.activity.launcher.EXTRA_LOGIN_RESULT_ACCOUNT_KIND
import team.mino.core.navigation.activity.launcher.EXTRA_LOGIN_RESULT_HAS_PROFILE
import team.mino.core.navigation.activity.launcher.EXTRA_LOGIN_RESULT_PROVIDER
import team.mino.core.navigation.activity.launcher.LOGIN_ACCOUNT_KIND_EXISTING
import team.mino.core.navigation.activity.launcher.LOGIN_ACCOUNT_KIND_NEW
import team.mino.core.navigation.activity.launcher.LOGIN_ACCOUNT_KIND_UNKNOWN
import team.mino.core.navigation.activity.launcher.LOGIN_ENTRY_START
import team.mino.core.navigation.activity.launcher.LOGIN_PROVIDER_GOOGLE
import team.mino.core.navigation.activity.launcher.LOGIN_PROVIDER_KAKAO
import team.mino.core.navigation.entry.SessionFreeActivity
import team.mino.feature.login.auth.SocialLoginClient
import team.mino.feature.login.main.model.LoginEntry
import team.mino.feature.login.main.vm.LoginSideEffect
import javax.inject.Inject

/**
 * 로그인 화면과 로그인 시트의 진입 Activity. 어느 쪽으로 그릴지는 여는 맥락([EXTRA_LOGIN_ENTRY])이 정한다.
 *
 * 다음 행선지를 직접 열지 않고 결과만 돌려준다. 인자와 결과의 계약은
 * docs/specs/login/contracts/login-launcher.md가 소유한다.
 */
@AndroidEntryPoint
class LoginActivity :
    ComponentActivity(),
    SessionFreeActivity {
    @Inject
    internal lateinit var socialLoginClient: SocialLoginClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val entry = intent.getStringExtra(EXTRA_LOGIN_ENTRY)
        val startDestination =
            LoginMain(
                entry = entry ?: LOGIN_ENTRY_START,
                hasInvite =
                    LoginEntry.from(entry) == LoginEntry.Start &&
                        intent.getBooleanExtra(EXTRA_LOGIN_HAS_INVITE, false),
            )

        enableEdgeToEdge()
        setContent {
            MinoAndroidAppTheme {
                LoginShell(
                    startDestination = startDestination,
                    requestIdToken = { provider -> socialLoginClient.requestIdToken(this, provider) },
                    onFinish = ::finishWithSession,
                    onCancel = {
                        setResult(RESULT_CANCELED)
                        finish()
                    },
                    onMoveToBackground = { moveTaskToBack(true) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    private fun finishWithSession(login: LoginSideEffect.FinishWithLogin?) {
        setResult(RESULT_OK, login?.toResultIntent())
        finish()
    }

    private fun LoginSideEffect.FinishWithLogin.toResultIntent(): Intent =
        Intent()
            .putExtra(EXTRA_LOGIN_RESULT_HAS_PROFILE, hasProfile)
            .putExtra(
                EXTRA_LOGIN_RESULT_ACCOUNT_KIND,
                when (accountKind) {
                    LoginAccountKind.NEW -> LOGIN_ACCOUNT_KIND_NEW
                    LoginAccountKind.EXISTING -> LOGIN_ACCOUNT_KIND_EXISTING
                    LoginAccountKind.UNKNOWN -> LOGIN_ACCOUNT_KIND_UNKNOWN
                },
            ).apply {
                when (provider) {
                    SocialProvider.Kakao -> putExtra(EXTRA_LOGIN_RESULT_PROVIDER, LOGIN_PROVIDER_KAKAO)
                    SocialProvider.Google -> putExtra(EXTRA_LOGIN_RESULT_PROVIDER, LOGIN_PROVIDER_GOOGLE)
                    null -> Unit
                }
            }
}
