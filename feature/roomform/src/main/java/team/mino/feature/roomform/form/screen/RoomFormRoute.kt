package team.mino.feature.roomform.form.screen

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import team.mino.core.common.ui.architecture.CollectSideEffect
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.common.ui.scaffold.LocalSnackbarHostState
import team.mino.core.domain.model.LoginAccountKind
import team.mino.feature.roomform.R
import team.mino.feature.roomform.entry.model.LoginNotice
import team.mino.feature.roomform.form.vm.RoomFormOutcome
import team.mino.feature.roomform.form.vm.RoomFormSideEffect
import team.mino.feature.roomform.form.vm.RoomFormViewModel

@Composable
internal fun RoomFormRoute(
    loginNotice: LoginNotice?,
    onFinish: (RoomFormOutcome) -> Unit,
    onMoveToBackground: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RoomFormViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LoginNoticeEffect(loginNotice)

    CollectSideEffect(viewModel.sideEffect) { effect ->
        when (effect) {
            is RoomFormSideEffect.Finish -> onFinish(effect.outcome)
            RoomFormSideEffect.MoveToBackground -> onMoveToBackground()
        }
    }

    RoomFormScreen(
        state = state,
        modifier = modifier,
    )
}

/** 로그인 완료를 셸의 스낵바로 한 번 알린다. 화면이 다시 만들어져도 되풀이하지 않는다. */
@Composable
internal fun LoginNoticeEffect(notice: LoginNotice?) {
    val snackbarHostState = LocalSnackbarHostState.current
    val resources = LocalResources.current
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(notice) {
        if (notice == null || shown) return@LaunchedEffect
        shown = true
        snackbarHostState.showSnackbar(notice.message(resources))
    }
}

/** 이미 쓰던 계정인지 확인하지 못했으면 첫째 줄만 보인다. */
private fun LoginNotice.message(resources: Resources): String {
    val providerName =
        resources.getString(
            when (provider) {
                SocialProvider.Kakao -> R.string.roomform_login_provider_kakao
                SocialProvider.Google -> R.string.roomform_login_provider_google
            },
        )
    val detail =
        when (accountKind) {
            LoginAccountKind.NEW -> resources.getString(R.string.roomform_login_new_account)
            LoginAccountKind.EXISTING -> resources.getString(R.string.roomform_login_existing_account)
            LoginAccountKind.UNKNOWN -> null
        }
    return listOfNotNull(resources.getString(R.string.roomform_login_succeeded, providerName), detail)
        .joinToString("\n")
}
