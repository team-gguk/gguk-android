package team.mino.feature.splash.main.screen

import android.app.Activity
import android.content.Intent
import android.content.res.Resources
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import team.mino.core.common.ui.architecture.CollectSideEffect
import team.mino.core.common.ui.error.CollectDomainError
import team.mino.core.common.ui.scaffold.LocalSnackbarHostState
import team.mino.core.common.ui.scaffold.MinoScaffold
import team.mino.core.common.ui.scaffold.MinoSnackbarIcon
import team.mino.core.common.ui.scaffold.MinoSnackbarVisuals
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.core.errorhandling.DomainErrorEmitter
import team.mino.core.errorhandling.MinoDomainException
import team.mino.feature.splash.R
import team.mino.feature.splash.main.vm.SplashIntent
import team.mino.feature.splash.main.vm.SplashSideEffect
import team.mino.feature.splash.main.vm.SplashViewModel

/**
 * 스플래시 화면의 연결부.
 *
 * 전환 신호만 콜백으로 올려보내고 `Launcher`를 직접 부르지 않는다 — Activity 전환은 Activity가
 * 시작한다(feature-navigation.md 1장). Screen이 올리는 조작은 참여하지 못했다는 확인창의 두 버튼뿐이다.
 *
 * 로그인만 결과를 받아 판정을 이어가야 해서 결과 수신은 여기 두고, 그 런처를 [onNavigateToLogin]에 실어
 * 올린다. 결과를 받을 ViewModel이 이 그래프 엔트리의 것이라 Activity에서는 닿지 않기 때문이다.
 * 세션 없이 돌아오면(뒤로가기) [onLoginCanceled]로 올린다.
 *
 * 판정 실패는 문구로 바꿔 셸의 스낵바로 올린다. 위치와 3초 뒤 거두는 것은 셸이, 안내 사이의 간격은 ViewModel이 맡는다.
 */
@Composable
internal fun SplashRoute(
    inviteCode: String?,
    skipsMinimumExposure: Boolean,
    onNavigateToMain: (startTab: String?) -> Unit,
    onNavigateToInvitedRoom: (roomId: String) -> Unit,
    onNavigateToHomeWithUnavailableInvite: (inviteCode: String) -> Unit,
    onNavigateToOnboarding: (fromInviteLink: Boolean) -> Unit,
    onNavigateToLogin: (resultLauncher: ActivityResultLauncher<Intent>, hasInvite: Boolean) -> Unit,
    onLoginCanceled: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SplashViewModel = hiltViewModel(),
) {
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val snackbarHostState = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    var noticeJob by remember { mutableStateOf<Job?>(null) }

    val loginResultLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                viewModel.processIntent(SplashIntent.LoginFinished)
            } else {
                onLoginCanceled()
            }
        }

    // 진입 신호는 화면이 보이는 순간 한 번. 중복 진입 방어는 ViewModel이 갖는다.
    LaunchedEffect(viewModel) {
        viewModel.processIntent(SplashIntent.Start(inviteCode, skipsMinimumExposure))
    }

    CollectSideEffect(viewModel.sideEffect) { effect ->
        when (effect) {
            is SplashSideEffect.OpenLogin -> onNavigateToLogin(loginResultLauncher, effect.hasInvite)
            is SplashSideEffect.OpenOnboarding -> onNavigateToOnboarding(effect.fromInviteLink)
            is SplashSideEffect.OpenMain -> onNavigateToMain(effect.startTab)
            is SplashSideEffect.OpenInvitedRoom -> onNavigateToInvitedRoom(effect.roomId)
            is SplashSideEffect.OpenHomeWithUnavailableInvite ->
                onNavigateToHomeWithUnavailableInvite(effect.inviteCode)
        }
    }

    // showSnackbar는 사라질 때까지 중단되므로 따로 띄워 수집을 막지 않는다. 앱이 가려진 동안 쌓인 실패는 돌아올 때
    // 한꺼번에 오는데, 앞의 안내를 접어 호스트의 대기열에 쌓이지 않고 마지막 것만 보이게 한다.
    // ViewModel을 하위 Composable로 흘려보내지 않도록 방출자 타입으로 좁혀 넘긴다.
    val errorEmitter: DomainErrorEmitter = viewModel
    CollectDomainError(errorEmitter) { error ->
        noticeJob?.cancel()
        noticeJob = scope.launch { snackbarHostState.showSnackbar(snackbarVisualsOf(error, resources)) }
    }

    SplashScreen(
        isSpinnerVisible = uiState.isSpinnerVisible,
        joinFailure = uiState.joinFailure,
        onJoinRetryClick = { viewModel.processIntent(SplashIntent.JoinRetryClicked) },
        onJoinLaterClick = { viewModel.processIntent(SplashIntent.JoinLaterClicked) },
        modifier = modifier,
    )
}

/**
 * 리프별 사용자 문구. 공통 매퍼를 두지 않고 화면마다 자기 문맥에 맞춰 적는다
 * (에러 처리 규약 §8 — 리프별 문구 정책이 미정이다).
 *
 * 연결 자체가 안 된 것과 그 밖의 사유는 사용자가 취할 행동이 달라 문구를 가른다(FR-008·FR-009).
 * 세션 발급 실패(`Auth`)도 서버 조회 실패(`Http`)도 사용자가 할 수 있는 일은 같으므로 한 갈래다.
 */
private fun snackbarVisualsOf(
    error: MinoDomainException,
    resources: Resources,
): MinoSnackbarVisuals =
    when (error) {
        is MinoDomainException.Network ->
            MinoSnackbarVisuals(
                message = resources.getString(R.string.splash_error_network),
                icon = MinoSnackbarIcon.Error,
            )

        is MinoDomainException.Http, is MinoDomainException.Auth ->
            MinoSnackbarVisuals(
                message = resources.getString(R.string.splash_error_other_title),
                description = resources.getString(R.string.splash_error_other_description),
                icon = MinoSnackbarIcon.Error,
            )
    }

/** 인터넷이 끊겨 판정하지 못했을 때. 스낵바는 3초 뒤 사라진다. */
@UiModePreviews
@Composable
private fun SplashNetworkErrorPreview() {
    SplashErrorPreviewContent(error = MinoDomainException.Network(cause = Exception()))
}

/** 그 밖의 이유로 판정하지 못했을 때. 스낵바는 3초 뒤 사라진다. */
@UiModePreviews
@Composable
private fun SplashOtherErrorPreview() {
    SplashErrorPreviewContent(error = MinoDomainException.Auth(cause = Exception()))
}

@Composable
private fun SplashErrorPreviewContent(
    error: MinoDomainException,
    modifier: Modifier = Modifier,
) {
    MinoAndroidAppTheme {
        MinoScaffold(
            modifier = modifier,
            containerColor = MinoAndroidTheme.colors.backgroundNormalAlternative,
        ) { _ ->
            val resources = LocalResources.current
            val snackbarHostState = LocalSnackbarHostState.current
            LaunchedEffect(Unit) { snackbarHostState.showSnackbar(snackbarVisualsOf(error, resources)) }
            SplashScreen(
                isSpinnerVisible = true,
                joinFailure = null,
                onJoinRetryClick = {},
                onJoinLaterClick = {},
            )
        }
    }
}
