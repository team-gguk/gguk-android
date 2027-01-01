package team.mino.feature.roomform.form.screen

import android.content.res.Resources
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import team.mino.core.common.ui.architecture.CollectSideEffect
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.common.ui.error.CollectDomainError
import team.mino.core.common.ui.scaffold.LocalSnackbarHostState
import team.mino.core.common.ui.scaffold.MinoSnackbarIcon
import team.mino.core.common.ui.scaffold.MinoSnackbarVisuals
import team.mino.core.domain.model.LoginAccountKind
import team.mino.core.errorhandling.DomainErrorEmitter
import team.mino.core.errorhandling.MinoDomainException
import team.mino.feature.roomform.R
import team.mino.feature.roomform.entry.model.LoginNotice
import team.mino.feature.roomform.form.model.RoomFormMode
import team.mino.feature.roomform.form.vm.RoomFormIntent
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

    // 폼을 처음 그릴 때의 값으로 만들고 따로 저장하지 않는다. 화면을 돌리면 ViewModel의 값으로 다시 만든다.
    val isFormReady = state.isFormReady
    val descriptionState = remember(isFormReady) { TextFieldState(state.values.description) }
    LaunchedEffect(descriptionState, isFormReady, state.isSubmitting) {
        // 불러오는 동안의 빈 버퍼를 보내면 막 불러온 설명을 덮을 수 있다.
        // 처리 중에 보낸 것은 버려지므로, 끝난 뒤 버퍼의 값을 다시 보내 화면과 상태를 맞춘다.
        if (!isFormReady || state.isSubmitting) return@LaunchedEffect
        snapshotFlow { descriptionState.text.toString() }
            .collect { viewModel.processIntent(RoomFormIntent.DescriptionChanged(it)) }
    }

    CollectSideEffect(viewModel.sideEffect) { effect ->
        when (effect) {
            is RoomFormSideEffect.Finish -> onFinish(effect.outcome)
            RoomFormSideEffect.MoveToBackground -> onMoveToBackground()
        }
    }

    val errorEmitter: DomainErrorEmitter = viewModel
    SubmitErrorEffect(emitter = errorEmitter, mode = state.mode)

    RoomFormScreen(
        state = state,
        descriptionState = descriptionState,
        onIntent = viewModel::processIntent,
        modifier = modifier,
    )
}

/** 저장 실패를 스낵바로 알린다. 떠 있던 안내가 있으면 기다리지 않고 바꾼다. */
@Composable
private fun SubmitErrorEffect(
    emitter: DomainErrorEmitter,
    mode: RoomFormMode,
) {
    val snackbarHostState = LocalSnackbarHostState.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    CollectDomainError(emitter) { error ->
        snackbarHostState.currentSnackbarData?.dismiss()
        scope.launch { snackbarHostState.showSnackbar(error.toSnackbarVisuals(mode, resources)) }
    }
}

private fun MinoDomainException.toSnackbarVisuals(
    mode: RoomFormMode,
    resources: Resources,
): MinoSnackbarVisuals =
    when (this) {
        is MinoDomainException.Network ->
            MinoSnackbarVisuals(
                message = resources.getString(R.string.roomform_error_network),
                icon = MinoSnackbarIcon.Error,
            )

        is MinoDomainException.Http,
        is MinoDomainException.Auth,
        ->
            MinoSnackbarVisuals(
                message = resources.getString(
                    when (mode) {
                        is RoomFormMode.Create -> R.string.roomform_error_create_failed
                        is RoomFormMode.Edit -> R.string.roomform_error_edit_failed
                    },
                ),
                description = resources.getString(R.string.roomform_error_try_later),
                icon = MinoSnackbarIcon.Error,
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
