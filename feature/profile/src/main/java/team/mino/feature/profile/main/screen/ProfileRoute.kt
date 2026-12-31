package team.mino.feature.profile.main.screen

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import team.mino.core.common.ui.architecture.CollectSideEffect
import team.mino.core.common.ui.error.CollectDomainError
import team.mino.core.common.ui.scaffold.LocalSnackbarHostState
import team.mino.core.errorhandling.DomainErrorEmitter
import team.mino.core.errorhandling.MinoDomainException
import team.mino.feature.profile.R
import team.mino.feature.profile.main.vm.ProfileIntent
import team.mino.feature.profile.main.vm.ProfileSideEffect
import team.mino.feature.profile.main.vm.ProfileViewModel

/**
 * [ProfileScreen]의 연결부. ViewModel을 얻어 상태를 구독하고 인텐트를 넘긴다.
 *
 * 다음 목적지는 이 화면이 정하지 않는다 — 저장이 끝났다는 신호와 로그인, 닫기, 백그라운드 전환을 콜백으로
 * 올려보내고, 실행은 받는 쪽이 한다.
 *
 * 저장 실패는 상태가 아니라 ViewModel 인스턴스별 채널로 오므로 셸이 아니라 여기서 수집해
 * 셸이 내려준 스낵바 호스트에 띄운다(에러 처리 규약 §5·§6).
 */
@Composable
internal fun ProfileRoute(
    onSaveCompleted: () -> Unit,
    onOpenLogin: () -> Unit,
    onClose: () -> Unit,
    onMoveToBackground: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current

    BackHandler { viewModel.processIntent(ProfileIntent.BackClicked) }

    CollectSideEffect(viewModel.sideEffect) { effect ->
        when (effect) {
            ProfileSideEffect.SaveCompleted -> onSaveCompleted()
            ProfileSideEffect.OpenLogin -> onOpenLogin()
            ProfileSideEffect.Close -> onClose()
            ProfileSideEffect.MoveToBackground -> onMoveToBackground()
        }
    }

    val errorEmitter: DomainErrorEmitter = viewModel
    CollectDomainError(errorEmitter) { error ->
        messageResOf(error)?.let { messageRes ->
            scope.launch { snackbarHostState.showSnackbar(resources.getString(messageRes)) }
        }
    }

    ProfileScreen(
        state = state,
        onIntent = viewModel::processIntent,
        modifier = modifier,
    )
}

/**
 * 저장 실패의 사용자 문구. 안내하지 않는 리프는 `null`이다.
 *
 * `Auth`는 세션이 끝났다는 뜻이라 저장 실패로 알리지 않는다. 로그인 화면으로의 이동은 `SessionGuard`가 맡는다.
 */
@StringRes
private fun messageResOf(error: MinoDomainException): Int? =
    when (error) {
        is MinoDomainException.Network, is MinoDomainException.Http -> R.string.profile_error_save_failed
        is MinoDomainException.Auth -> null
    }
