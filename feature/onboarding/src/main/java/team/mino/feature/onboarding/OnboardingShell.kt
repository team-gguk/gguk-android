package team.mino.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import team.mino.core.analytics.screen.TrackScreenViews
import team.mino.core.common.ui.architecture.CollectSideEffect
import team.mino.core.common.ui.scaffold.MinoScaffold
import team.mino.feature.onboarding.flow.component.OnboardingInvitationOverlay
import team.mino.feature.onboarding.flow.vm.InvitationStatus
import team.mino.feature.onboarding.flow.vm.OnboardingFlowIntent
import team.mino.feature.onboarding.flow.vm.OnboardingFlowSideEffect
import team.mino.feature.onboarding.flow.vm.OnboardingFlowViewModel

/**
 * `:feature:onboarding`의 진입 컴포저블. 화면의 규칙은
 * `docs/specs/onboarding-flow/contracts/onboarding-flow-ui.md`가 소유한다.
 *
 * [MinoScaffold]에 `bottomBar`를 넘기지 않아 온보딩 동안 하단 탭이 보이지 않는다(FR-005).
 *
 * [OnboardingFlowSideEffect]는 여기서만 수집한다. 채널의 소비자가 하나라 나눠 받으면 한쪽이 다른 쪽의 지시를
 * 가져간다. 그래프 이동은 셸이 하고, 다른 Activity를 여는 일은 콜백으로 올린다.
 *
 * @param fromInviteLink 멈춘 온보딩을 초대 링크로 다시 열었는지.
 * @param viewModel Activity가 결과를 넘기는 것과 같은 인스턴스다. 셸은 NavHost 위에 있어 Activity의 스토어를 쓴다.
 */
@Composable
internal fun OnboardingShell(
    fromInviteLink: Boolean,
    onLaunchProfile: () -> Unit,
    onLaunchRoomForm: (roomId: String?) -> Unit,
    onNavigateToHome: () -> Unit,
    onNavigateToHomeWithRoom: (String) -> Unit,
    onNavigateToHomeWithUnavailableInvite: (inviteCode: String) -> Unit,
    onShareInviteLink: (String) -> Unit,
    onBackToBackground: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnboardingFlowViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    TrackScreenViews(navController)

    CollectSideEffect(viewModel.sideEffect) { effect ->
        when (effect) {
            OnboardingFlowSideEffect.LaunchProfile -> onLaunchProfile()
            is OnboardingFlowSideEffect.LaunchRoomForm -> onLaunchRoomForm(effect.roomId)
            is OnboardingFlowSideEffect.NavigateToInvite -> navController.replaceWith(OnboardingInvite(effect.roomId))
            OnboardingFlowSideEffect.NavigateToTutorial -> navController.replaceWith(OnboardingTutorial)
            OnboardingFlowSideEffect.NavigateToHome -> onNavigateToHome()
            is OnboardingFlowSideEffect.NavigateToHomeWithRoom -> onNavigateToHomeWithRoom(effect.roomId)
            is OnboardingFlowSideEffect.NavigateToHomeWithUnavailableInvite ->
                onNavigateToHomeWithUnavailableInvite(effect.inviteCode)
        }
    }

    // 회전하면 다시 보내지만 ViewModel이 첫 번째만 처리한다.
    LaunchedEffect(Unit) { viewModel.processIntent(OnboardingFlowIntent.Start(fromInviteLink)) }

    // 기록과 단계는 바꾸지 않는다(contracts/onboarding-flow-ui.md §3).
    BackHandler(onBack = onBackToBackground)

    Box(modifier = modifier) {
        MinoScaffold(
            // 오버레이는 터치만 막는다. 보조 기술은 가려진 화면의 버튼도 누를 수 있어 시맨틱을 함께 지운다.
            modifier = if (state.invitation is InvitationStatus.InProgress) {
                Modifier.clearAndSetSemantics {}
            } else {
                Modifier
            },
        ) { innerPadding ->
            OnboardingNavHost(
                navController = navController,
                onShareInviteLink = onShareInviteLink,
                onInviteBack = { viewModel.processIntent(OnboardingFlowIntent.InviteBackClicked) },
                onInviteClosed = { viewModel.processIntent(OnboardingFlowIntent.InviteClosed) },
                onTutorialFinished = { viewModel.processIntent(OnboardingFlowIntent.TutorialFinished) },
                modifier = Modifier.padding(innerPadding),
            )
        }
        OnboardingInvitationOverlay(
            status = state.invitation,
            onRetry = { viewModel.processIntent(OnboardingFlowIntent.InvitationRetryClicked) },
            onLater = { viewModel.processIntent(OnboardingFlowIntent.InvitationLaterClicked) },
            onUnavailableConfirm = {
                viewModel.processIntent(OnboardingFlowIntent.InvitationUnavailableConfirmed)
            },
            onBackInProgress = onBackToBackground,
        )
    }
}

/** 앞 화면을 백스택에서 지우고 [route]로 옮긴다. 뒤로가기로 앞 단계에 닿지 않게 한다. */
private fun NavHostController.replaceWith(route: Any) {
    val current = currentDestination?.id
    navigate(route) {
        if (current != null) popUpTo(current) { inclusive = true }
    }
}
