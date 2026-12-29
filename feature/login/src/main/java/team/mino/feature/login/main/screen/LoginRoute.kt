package team.mino.feature.login.main.screen

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import team.mino.core.common.ui.architecture.CollectSideEffect
import team.mino.core.common.ui.component.login.LoginSheet
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.common.ui.scaffold.LocalSnackbarHostState
import team.mino.core.domain.model.SessionEndReason
import team.mino.feature.login.R
import team.mino.feature.login.auth.SocialLoginOutcome
import team.mino.feature.login.main.component.LoginDialog
import team.mino.feature.login.main.model.LoginEntry
import team.mino.feature.login.main.vm.LoginIntent
import team.mino.feature.login.main.vm.LoginSideEffect
import team.mino.feature.login.main.vm.LoginViewModel

/**
 * 로그인의 연결부. 여는 맥락에 따라 [LoginScreen]이나 [LoginSheet]를 그린다.
 *
 * 화면을 마치는 신호만 올린다 — 다음 행선지는 로그인을 연 호출자가 정한다.
 */
@Composable
internal fun LoginRoute(
    requestIdToken: suspend (SocialProvider) -> SocialLoginOutcome,
    onFinish: (LoginSideEffect.FinishWithLogin?) -> Unit,
    onLinkFinish: (SocialProvider?) -> Unit,
    onCancel: () -> Unit,
    onMoveToBackground: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val snackbarHostState = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current

    CollectSideEffect(viewModel.sideEffect) { effect ->
        when (effect) {
            LoginSideEffect.Finish -> onFinish(null)

            is LoginSideEffect.FinishWithLogin -> onFinish(effect)

            is LoginSideEffect.FinishWithLink -> onLinkFinish(effect.provider)

            is LoginSideEffect.RequestIdToken ->
                scope.launch {
                    val outcome =
                        try {
                            requestIdToken(effect.provider)
                        } catch (e: CancellationException) {
                            // 인증 중 Activity가 다시 만들어지면 결과를 받을 수 없다. 알리지 않으면 ViewModel이 계속 기다린다.
                            viewModel.processIntent(LoginIntent.SocialLoginFinished(SocialLoginOutcome.Cancelled))
                            throw e
                        }
                    viewModel.processIntent(LoginIntent.SocialLoginFinished(outcome))
                }

            is LoginSideEffect.ShowLoginFailed -> {
                val message = resources.getString(failedMessageResOf(viewModel.state.value.entry, effect.isNetwork))
                scope.launch { snackbarHostState.showSnackbar(message) }
            }

            LoginSideEffect.ShowUsedByOtherAccount -> {
                val message = resources.getString(R.string.login_add_method_used_by_other_account)
                scope.launch { snackbarHostState.showSnackbar(message) }
            }

            is LoginSideEffect.ShowSessionEnded -> {
                val message = resources.getString(messageResOf(effect.reason))
                scope.launch { snackbarHostState.showSnackbar(message) }
            }
        }
    }

    // 시트와 대화상자의 뒤로가기는 각자의 창이 먼저 받는다.
    BackHandler {
        when {
            state.entry == LoginEntry.Start -> onMoveToBackground()
            !state.isInProgress -> onCancel()
        }
    }

    val sheetPurpose = state.entry.sheetPurpose
    if (sheetPurpose == null) {
        LoginScreen(
            state = state,
            onIntent = viewModel::processIntent,
            onCloseClick = onCancel,
            modifier = modifier,
        )
    } else {
        Box(modifier = modifier) {
            if (!state.isMigrating && !state.isMigrationFailed && !state.isProfileCheckFailed) {
                LoginSheet(
                    purpose = sheetPurpose,
                    onSocialLoginClick = { viewModel.processIntent(LoginIntent.SocialLoginClicked(it)) },
                    onDismissRequest = onCancel,
                    // 셸도 같은 호스트를 그리지만 시트 창 뒤에 가려진다.
                    snackbarHostState = snackbarHostState,
                    isInProgress = state.isInProgress,
                    loadingProvider = state.loadingProvider,
                    providers = state.providers,
                )
            }
            LoginDialog(
                state = state,
                onIntent = { intent ->
                    // [나중에 하기]는 시트를 열기 전의 화면으로 돌아간다.
                    if (intent == LoginIntent.MigrationErrorDismissed) onCancel() else viewModel.processIntent(intent)
                },
            )
        }
    }
}

@StringRes
private fun failedMessageResOf(
    entry: LoginEntry,
    isNetwork: Boolean,
): Int =
    if (entry == LoginEntry.AddMethod) {
        if (isNetwork) R.string.login_add_method_failed_network else R.string.login_add_method_failed_temporary
    } else {
        if (isNetwork) R.string.login_failed_network else R.string.login_failed_temporary
    }

@StringRes
private fun messageResOf(reason: SessionEndReason): Int =
    when (reason) {
        SessionEndReason.GUEST_EXPIRED -> R.string.login_session_guest_expired
        SessionEndReason.MEMBER_EXPIRED -> R.string.login_session_member_expired
        SessionEndReason.LOGGED_OUT -> R.string.login_session_logged_out
        SessionEndReason.WITHDRAWN -> R.string.login_session_withdrawn
    }
