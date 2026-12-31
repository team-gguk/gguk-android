package team.mino.feature.profile

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import dagger.hilt.android.AndroidEntryPoint
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.navigation.activity.launcher.EXTRA_LOGIN_ENTRY
import team.mino.core.navigation.activity.launcher.EXTRA_LOGIN_RESULT_HAS_PROFILE
import team.mino.core.navigation.activity.launcher.EXTRA_PROFILE_ENTRY_POINT
import team.mino.core.navigation.activity.launcher.EXTRA_PROFILE_RESULT_SIGNED_IN
import team.mino.core.navigation.activity.launcher.LOGIN_ENTRY_ONBOARDING
import team.mino.core.navigation.activity.launcher.LoginLauncher
import javax.inject.Inject

@AndroidEntryPoint
class ProfileActivity : ComponentActivity() {
    @Inject
    lateinit var loginLauncher: LoginLauncher

    /* 프로필이 있는 계정으로 로그인했을 때만 닫는다. 시트를 닫았거나 프로필이 없는 계정이면 아무것도 하지 않아
     * 입력하던 값이 그대로 남는다. */
    private val loginResultLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val hasProfile = result.data?.getBooleanExtra(EXTRA_LOGIN_RESULT_HAS_PROFILE, false) == true
            if (result.resultCode == RESULT_OK && hasProfile) finishWithSignedIn()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        /* 진입점 문자열은 해석하지 않고 시작 라우트에 그대로 싣는다. 값이 없거나 알 수 없는 값이면
         * ViewModel이 마이페이지 진입으로 읽는다(ProfileEntryPoint.from). */
        val entryPoint = intent.getStringExtra(EXTRA_PROFILE_ENTRY_POINT).orEmpty()

        enableEdgeToEdge()
        setContent {
            MinoAndroidAppTheme {
                ProfileShell(
                    startDestination = ProfileMain(entryPoint),
                    onSaveCompleted = ::finishWithSaved,
                    onOpenLogin = ::openLogin,
                    onClose = ::finish,
                    onMoveToBackground = { moveTaskToBack(true) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    private fun openLogin() {
        loginLauncher.launch(this, resultLauncher = loginResultLauncher) {
            putExtra(EXTRA_LOGIN_ENTRY, LOGIN_ENTRY_ONBOARDING)
        }
    }

    // 저장하지 않고 닫는다. 저장을 마친 결과와는 이 extra로만 갈린다.
    private fun finishWithSignedIn() {
        setResult(RESULT_OK, Intent().putExtra(EXTRA_PROFILE_RESULT_SIGNED_IN, true))
        finish()
    }

    /* 저장 사실만 코드로 알린다. 저장된 값의 원천은 ProfileRepository.observeProfile()이므로
     * 결과 Intent에 프로필 값을 싣지 않는다(launcher 계약 §결과). */
    private fun finishWithSaved() {
        setResult(RESULT_OK)
        finish()
    }
}
