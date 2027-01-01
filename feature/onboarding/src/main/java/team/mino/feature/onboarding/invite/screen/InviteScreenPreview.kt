package team.mino.feature.onboarding.invite.screen

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import team.mino.core.common.ui.scaffold.LocalSnackbarHostState
import team.mino.core.common.ui.scaffold.MinoScaffold
import team.mino.core.common.ui.scaffold.MinoSnackbarIcon
import team.mino.core.common.ui.scaffold.MinoSnackbarVisuals
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.feature.onboarding.R

/*
 * InviteScreen의 렌더 프리뷰.
 *
 * 화면 자체는 한 장이다 — 링크를 확보했든 못 했든 같은 화면이라 갈래가 없다
 * (contracts/onboarding-flow-ui.md §3.2·§3.4). 나머지는 그 위에 스낵바가 뜬 모습이고, 스낵바는
 * 셸이 그리므로 셸로 감싸 띄운다.
 */

@UiModePreviews
@Composable
private fun InviteScreenPreview() {
    MinoAndroidAppTheme {
        InviteScreen(
            onIntent = {},
            onBack = {},
            onClose = {},
        )
    }
}

/** 링크를 복사한 뒤의 안내. 3초 뒤 사라진다. */
@UiModePreviews
@Composable
private fun InviteScreenLinkCopiedPreview() {
    InviteSnackbarPreviewContent(
        visuals = MinoSnackbarVisuals(message = stringResource(R.string.onboarding_invite_link_copied)),
    )
}

/** 링크가 없는 채로 버튼을 눌렀을 때의 안내. 3초 뒤 사라진다. */
@UiModePreviews
@Composable
private fun InviteScreenLinkUnavailablePreview() {
    InviteSnackbarPreviewContent(
        visuals = MinoSnackbarVisuals(
            message = stringResource(R.string.onboarding_invite_error_link_unavailable),
            description = stringResource(R.string.onboarding_invite_error_link_unavailable_description),
            icon = MinoSnackbarIcon.None,
        ),
    )
}

@Composable
private fun InviteSnackbarPreviewContent(
    visuals: SnackbarVisuals,
    modifier: Modifier = Modifier,
) {
    MinoAndroidAppTheme {
        MinoScaffold(modifier = modifier) { innerPadding ->
            val hostState = LocalSnackbarHostState.current
            LaunchedEffect(Unit) { hostState.showSnackbar(visuals) }
            InviteScreen(
                onIntent = {},
                onBack = {},
                onClose = {},
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}
