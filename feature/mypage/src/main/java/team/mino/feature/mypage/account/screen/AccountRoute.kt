package team.mino.feature.mypage.account.screen

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import team.mino.core.common.ui.architecture.CollectSideEffect
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.common.ui.error.CollectDomainError
import team.mino.core.common.ui.scaffold.LocalSnackbarHostState
import team.mino.core.errorhandling.DomainErrorEmitter
import team.mino.core.navigation.activity.launcher.EXTRA_LOGIN_ENTRY
import team.mino.core.navigation.activity.launcher.EXTRA_LOGIN_PROVIDERS
import team.mino.core.navigation.activity.launcher.EXTRA_LOGIN_RESULT_PROVIDER
import team.mino.core.navigation.activity.launcher.LOGIN_ENTRY_ADD_METHOD
import team.mino.core.navigation.activity.launcher.LOGIN_PROVIDER_GOOGLE
import team.mino.core.navigation.activity.launcher.LOGIN_PROVIDER_KAKAO
import team.mino.feature.mypage.R
import team.mino.feature.mypage.account.vm.AccountIntent
import team.mino.feature.mypage.account.vm.AccountSideEffect
import team.mino.feature.mypage.account.vm.AccountViewModel
import team.mino.feature.mypage.nameRes

@Composable
internal fun AccountRoute(
    onBack: () -> Unit,
    onNavigateToWithdraw: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AccountViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val activity = checkNotNull(LocalActivity.current) { "AccountRoute는 Activity 컨텍스트 안에서만 그려진다." }
    val resources = LocalResources.current
    val snackbarHostState = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val signOutFailedMessage = stringResource(R.string.mypage_account_sign_out_failed)
    val unlinkFailedMessage = stringResource(R.string.mypage_account_unlink_failed)

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.processIntent(AccountIntent.OnScreenResumed)
    }

    val addMethodLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val key = result.data?.getStringExtra(EXTRA_LOGIN_RESULT_PROVIDER)
                viewModel.processIntent(
                    AccountIntent.OnMethodAdded(SocialProvider.entries.find { it.launcherKey == key }),
                )
            }
        }

    // 로그아웃과 해제의 실패만 스낵바로 알린다. 수단 조회 실패는 화면 상태로 보인다.
    val errorEmitter: DomainErrorEmitter = viewModel
    CollectDomainError(emitter = errorEmitter) {
        scope.launch { snackbarHostState.showSnackbar(signOutFailedMessage) }
    }
    CollectDomainError(emitter = viewModel.unlinkErrors) {
        scope.launch { snackbarHostState.showSnackbar(unlinkFailedMessage) }
    }

    CollectSideEffect(viewModel.sideEffect) { effect ->
        when (effect) {
            AccountSideEffect.NavigateBack -> onBack()
            AccountSideEffect.NavigateToWithdraw -> onNavigateToWithdraw()

            is AccountSideEffect.NavigateToAddMethod ->
                viewModel.loginLauncher.launch(activity, resultLauncher = addMethodLauncher) {
                    putExtra(EXTRA_LOGIN_ENTRY, LOGIN_ENTRY_ADD_METHOD)
                    putStringArrayListExtra(
                        EXTRA_LOGIN_PROVIDERS,
                        effect.providers.mapTo(ArrayList()) { it.launcherKey },
                    )
                }

            is AccountSideEffect.ShowMethodAdded -> {
                val name = resources.getString(effect.provider.nameRes)
                val message = resources.getString(R.string.mypage_account_method_added, name)
                scope.launch { snackbarHostState.showSnackbar(message) }
            }

            is AccountSideEffect.ShowMethodUnlinked -> {
                val name = resources.getString(effect.method.nameRes)
                val message = resources.getString(R.string.mypage_account_method_unlinked, name)
                scope.launch { snackbarHostState.showSnackbar(message) }
            }
        }
    }

    // 해제나 로그아웃을 처리하는 동안의 뒤로가기는 떠 있는 대화상자 창이 받아 ViewModel에서 무시된다.
    AccountScreen(state = state, onIntent = viewModel::processIntent, modifier = modifier)
}

private val SocialProvider.launcherKey: String
    get() =
        when (this) {
            SocialProvider.Kakao -> LOGIN_PROVIDER_KAKAO
            SocialProvider.Google -> LOGIN_PROVIDER_GOOGLE
        }
