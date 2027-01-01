package team.mino.feature.onboarding.flow.component

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import team.mino.core.common.ui.component.dialog.MinoConfirmDialog
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.feature.onboarding.R
import team.mino.feature.onboarding.flow.vm.InvitationStatus
import team.mino.feature.onboarding.relay.screen.OnboardingRelayScreen

/**
 * 초대 참여의 진행 표시와 확인창. 셸이 그래프 위에 겹친다. 규칙은
 * `docs/specs/onboarding-flow/contracts/onboarding-flow-ui.md` §2 「겹쳐 그리는 것」이 소유한다.
 *
 * 진행 중에 막는 것은 터치와 뒤로가기다. 아래 화면을 보조 기술에서 숨기는 것은 그 화면을 가진 셸이 한다.
 *
 * @param onLater [나중에 하기]와, 그 확인창의 뒤로가기.
 * @param onUnavailableConfirm [확인]과, 그 확인창의 뒤로가기.
 * @param onBackInProgress 참여하는 동안의 뒤로가기.
 */
@Composable
internal fun OnboardingInvitationOverlay(
    status: InvitationStatus,
    onRetry: () -> Unit,
    onLater: () -> Unit,
    onUnavailableConfirm: () -> Unit,
    onBackInProgress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (status) {
        InvitationStatus.Idle -> Unit

        is InvitationStatus.InProgress -> {
            // 아래 화면이 자기 뒤로가기를 갖고 있어도 이쪽이 먼저 받는다.
            BackHandler(onBack = onBackInProgress)
            InvitationProgress(isVisible = status.isProgressVisible, modifier = modifier)
        }

        InvitationStatus.Unavailable ->
            MinoConfirmDialog(
                title = stringResource(R.string.onboarding_invitation_unavailable_title),
                message = stringResource(R.string.onboarding_invitation_unavailable_description),
                confirmLabel = stringResource(R.string.onboarding_invitation_unavailable_confirm),
                onConfirm = onUnavailableConfirm,
                onDismiss = onUnavailableConfirm,
                modifier = modifier,
                dismissOnClickOutside = false,
            )

        is InvitationStatus.Failed ->
            MinoConfirmDialog(
                title = stringResource(R.string.onboarding_invitation_failed_title),
                message = stringResource(
                    if (status.isNetworkError) {
                        R.string.onboarding_invitation_failed_network_description
                    } else {
                        R.string.onboarding_invitation_failed_description
                    },
                ),
                cancelLabel = stringResource(R.string.onboarding_invitation_failed_later),
                confirmLabel = stringResource(R.string.onboarding_invitation_failed_retry),
                onConfirm = onRetry,
                onDismiss = onLater,
                modifier = modifier,
                dismissOnClickOutside = false,
            )
    }
}

@Composable
private fun InvitationProgress(
    isVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            // 히트 테스트에 잡혀야 터치가 아래 화면으로 내려가지 않는다.
            .pointerInput(Unit) {},
        contentAlignment = Alignment.Center,
    ) {
        if (isVisible) {
            CircularProgressIndicator(color = MinoAndroidTheme.colors.primaryNormal)
        }
    }
}

@UiModePreviews
@Composable
private fun OnboardingInvitationOverlayInProgressPreview() {
    OverlayPreviewContent(status = InvitationStatus.InProgress(isProgressVisible = true))
}

@UiModePreviews
@Composable
private fun OnboardingInvitationOverlayUnavailablePreview() {
    OverlayPreviewContent(status = InvitationStatus.Unavailable)
}

@UiModePreviews
@Composable
private fun OnboardingInvitationOverlayFailedPreview() {
    OverlayPreviewContent(status = InvitationStatus.Failed(isNetworkError = false))
}

@UiModePreviews
@Composable
private fun OnboardingInvitationOverlayNetworkFailedPreview() {
    OverlayPreviewContent(status = InvitationStatus.Failed(isNetworkError = true))
}

@Composable
private fun OverlayPreviewContent(
    status: InvitationStatus,
    modifier: Modifier = Modifier,
) {
    MinoAndroidAppTheme {
        Box(modifier = modifier) {
            OnboardingRelayScreen()
            OnboardingInvitationOverlay(
                status = status,
                onRetry = {},
                onLater = {},
                onUnavailableConfirm = {},
                onBackInProgress = {},
            )
        }
    }
}
