package team.mino.feature.roomform

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import team.mino.core.common.ui.architecture.CollectSideEffect
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.domain.model.LoginAccountKind
import team.mino.core.navigation.activity.launcher.EXTRA_LOGIN_ENTRY
import team.mino.core.navigation.activity.launcher.EXTRA_LOGIN_RESULT_ACCOUNT_KIND
import team.mino.core.navigation.activity.launcher.EXTRA_LOGIN_RESULT_PROVIDER
import team.mino.core.navigation.activity.launcher.EXTRA_ROOM_FORM_ONBOARDING
import team.mino.core.navigation.activity.launcher.EXTRA_ROOM_FORM_RESULT_OUTCOME
import team.mino.core.navigation.activity.launcher.EXTRA_ROOM_FORM_RESULT_ROOM_ID
import team.mino.core.navigation.activity.launcher.EXTRA_ROOM_FORM_ROOM_ID
import team.mino.core.navigation.activity.launcher.LOGIN_ACCOUNT_KIND_EXISTING
import team.mino.core.navigation.activity.launcher.LOGIN_ACCOUNT_KIND_NEW
import team.mino.core.navigation.activity.launcher.LOGIN_ENTRY_CREATE_ROOM
import team.mino.core.navigation.activity.launcher.LOGIN_PROVIDER_GOOGLE
import team.mino.core.navigation.activity.launcher.LOGIN_PROVIDER_KAKAO
import team.mino.core.navigation.activity.launcher.LoginLauncher
import team.mino.core.navigation.activity.launcher.ROOM_FORM_OUTCOME_CREATED
import team.mino.core.navigation.activity.launcher.ROOM_FORM_OUTCOME_SKIPPED
import team.mino.core.navigation.activity.launcher.ROOM_FORM_OUTCOME_UPDATED
import team.mino.feature.roomform.entry.model.LoginNotice
import team.mino.feature.roomform.entry.vm.RoomFormEntryIntent
import team.mino.feature.roomform.entry.vm.RoomFormEntrySideEffect
import team.mino.feature.roomform.entry.vm.RoomFormEntryViewModel
import team.mino.feature.roomform.form.vm.RoomFormOutcome
import javax.inject.Inject

/**
 * 공동방을 만들고 고치는 폼의 진입점.
 *
 * 폼을 열어도 되는지는 [RoomFormEntryViewModel]이 정하고, 그때까지 아무것도 그리지 않는다.
 * 비회원이 새 방을 만들려 하면 폼 대신 로그인 시트를 연다. 만들기의 모든 진입점이 이 Activity를
 * 지나므로 판정도 여기 한 곳에 둔다.
 */
@AndroidEntryPoint
class RoomFormActivity : ComponentActivity() {
    @Inject
    lateinit var loginLauncher: LoginLauncher

    private val entryViewModel: RoomFormEntryViewModel by viewModels()

    private val loginResultLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            entryViewModel.processIntent(result.toEntryIntent())
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 두 인자의 기본값은 테스트용이라 누락해도 컴파일된다. 여기서는 반드시 둘 다 적는다.
        val startDestination =
            RoomForm(
                roomId = intent.getStringExtra(EXTRA_ROOM_FORM_ROOM_ID),
                isOnboarding = intent.getBooleanExtra(EXTRA_ROOM_FORM_ONBOARDING, false),
            )

        enableEdgeToEdge()
        setContent {
            val entryState by entryViewModel.state.collectAsStateWithLifecycle()

            CollectSideEffect(entryViewModel.sideEffect) { effect ->
                when (effect) {
                    RoomFormEntrySideEffect.OpenLogin -> openLogin()
                    is RoomFormEntrySideEffect.Finish -> finishWith(effect.outcome)
                }
            }

            if (entryState.isFormVisible) {
                MinoAndroidAppTheme {
                    RoomFormShell(
                        startDestination = startDestination,
                        loginNotice = entryState.loginNotice,
                        onFinish = ::finishWith,
                        onMoveToBackground = { moveTaskToBack(true) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }

    private fun openLogin() {
        entryViewModel.processIntent(RoomFormEntryIntent.LoginOpened)
        loginLauncher.launch(this, resultLauncher = loginResultLauncher) {
            putExtra(EXTRA_LOGIN_ENTRY, LOGIN_ENTRY_CREATE_ROOM)
        }
    }

    private fun ActivityResult.toEntryIntent(): RoomFormEntryIntent =
        if (resultCode == RESULT_OK) {
            RoomFormEntryIntent.LoggedIn(data?.toLoginNotice())
        } else {
            RoomFormEntryIntent.LoginCanceled
        }

    /** 수단이 없으면 알릴 로그인이 없다(login-launcher.md §2). */
    private fun Intent.toLoginNotice(): LoginNotice? {
        val provider =
            when (getStringExtra(EXTRA_LOGIN_RESULT_PROVIDER)) {
                LOGIN_PROVIDER_KAKAO -> SocialProvider.Kakao
                LOGIN_PROVIDER_GOOGLE -> SocialProvider.Google
                else -> return null
            }
        val accountKind =
            when (getStringExtra(EXTRA_LOGIN_RESULT_ACCOUNT_KIND)) {
                LOGIN_ACCOUNT_KIND_NEW -> LoginAccountKind.NEW
                LOGIN_ACCOUNT_KIND_EXISTING -> LoginAccountKind.EXISTING
                else -> LoginAccountKind.UNKNOWN
            }
        return LoginNotice(provider, accountKind)
    }

    /** 끝난 이유를 여는 쪽이 읽을 결과로 옮기는 유일한 곳이다(room-form-launcher.md §2). */
    private fun finishWith(outcome: RoomFormOutcome) {
        val (resultCode, data) =
            when (outcome) {
                is RoomFormOutcome.Created -> RESULT_OK to resultOf(ROOM_FORM_OUTCOME_CREATED, outcome.roomId)
                is RoomFormOutcome.Updated -> RESULT_OK to resultOf(ROOM_FORM_OUTCOME_UPDATED, outcome.roomId)
                RoomFormOutcome.Skipped -> RESULT_OK to resultOf(ROOM_FORM_OUTCOME_SKIPPED)
                RoomFormOutcome.Cancelled -> RESULT_CANCELED to null
            }
        setResult(resultCode, data)
        finish()
    }

    private fun resultOf(
        outcome: String,
        roomId: String? = null,
    ): Intent =
        Intent()
            .putExtra(EXTRA_ROOM_FORM_RESULT_OUTCOME, outcome)
            .apply { roomId?.let { putExtra(EXTRA_ROOM_FORM_RESULT_ROOM_ID, it) } }
}
