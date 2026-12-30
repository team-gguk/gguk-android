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
 * 방 생성·편집 폼의 진입 Activity.
 *
 * 진입 인자는 해석하지 않고 시작 라우트에 그대로 싣는다 — 편집이냐 생성이냐는 `roomId`의
 * 유무 하나로 갈리고(계약 §2), 그 판정은 ViewModel이 한다.
 *
 * 폼을 열어도 되는지는 [RoomFormEntryViewModel]이 먼저 정한다. 비회원이 새 방을 만들려 하면 폼 대신
 * 로그인 시트를 연다. 모든 진입점이 이 Activity를 지나므로 판정도 여기 한 곳에 둔다.
 *
 * 폼이 끝났다는 신호를 호출자가 읽는 결과로 옮기는 것은 이 Activity 한 곳이다.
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

        /* RoomForm의 두 인자는 기본값을 갖는다(테스트에서 ViewModel을 만들기 위한 대가).
         * 기본값이 인자 누락을 컴파일 시점에 감추므로 이 자리에서 둘 다 명시한다. */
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

    /* 네 갈래를 한 자리에서 결과 코드와 extra로 옮긴다. setResult 호출은 이 함수 하나뿐이어야
     * 결과 계약이 네 갈래로 닫힌다(계약 §3·§5). */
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
