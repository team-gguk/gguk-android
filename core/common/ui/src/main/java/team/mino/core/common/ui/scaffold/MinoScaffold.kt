package team.mino.core.common.ui.scaffold

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import team.mino.core.common.ui.R
import team.mino.core.common.ui.error.CollectUncaughtError
import team.mino.core.designsystem.component.snackbar.MinoSnackbar
import team.mino.core.designsystem.foundation.icons.MinoIcons
import team.mino.core.designsystem.foundation.icons.icons.Check
import team.mino.core.designsystem.foundation.icons.icons.CircleExclamationFill

/**
 * 네비게이션 셸(`XShell`)이 여는 프로젝트 표준 [Scaffold]. **Activity당 하나만** 연다.
 *
 * 화면 전환이 있으면 [content] 안에서 `MinoNavHost`를, 단일 화면이면 화면 컴포저블을 직접 그린다.
 * 미처리 예외(버그) 안내와 스낵바 호스트를 셸이 소유하므로 feature는 별도 배선이 필요 없다.
 * 도메인 에러는 ViewModel 인스턴스별 채널이라 셸이 아니라 Route가 [LocalSnackbarHostState]로 표시한다.
 *
 * 토스트의 **모양([MinoSnackbar])과 표출 위치**도 셸이 소유한다. 화면은 메시지를 올리는 데까지만
 * 관여하고 오프셋도 스낵바 컴포저블도 다루지 않는다
 * (`docs/adr/2026-08-24-snackbar-host-owned-by-mino-scaffold.md`). 하단에 고정된 버튼을 가리지 않아야 하는
 * 화면은 그 영역에 [snackbarAnchor]만 붙인다.
 *
 * 규약은 `docs/conventions/error_handling.md`와 `docs/architecture/feature-module.md` 4장 참조.
 */
@Composable
fun MinoScaffold(
    modifier: Modifier = Modifier,
    bottomBar: @Composable () -> Unit = {},
    containerColor: Color = MinoScaffoldDefaults.containerColor,
    content: @Composable (PaddingValues) -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarAnchorState = remember { SnackbarAnchorState() }
    val scope = rememberCoroutineScope()
    val message = stringResource(R.string.error_unknown)

    // 미처리 예외는 전역 채널로 오므로 화면이 아니라 셸이 한 번만 수집한다. RESUMED Activity가
    // 최대 1개라는 전제로 이중 수신이 없으므로, 한 Activity에서 셸을 두 번 열면 안 된다.
    CollectUncaughtError {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    CompositionLocalProvider(LocalSnackbarHostState provides snackbarHostState) {
        Box(modifier = modifier.snackbarAnchorHost(snackbarAnchorState)) {
            Scaffold(
                bottomBar = bottomBar,
                snackbarHost = {},
                containerColor = containerColor,
                content = content,
            )

            // 표출 위치의 기준선이 스크린 하단이라 Scaffold의 snackbarHost 슬롯을 비워 두고 셸이
            // 직접 얹는다. 그 슬롯은 호스트를 bottomBar 위에 놓아 하단 바 유무로 기준선이 갈린다
            // (`docs/adr/2026-08-24-snackbar-host-owned-by-mino-scaffold.md`).
            //
            // 엣지투엣지 처리(status bar 투명화) 이후 Box 하단이 화면 물리적 끝(내비게이션 바 영역 포함)이
            // 됐다 — 시스템 내비게이션 바가 있는 기기는 그 인셋 위로 35.5dp(Figma 실측)를 더 띄우고,
            // 내비게이션 바가 없는(제스처 인셋이 0인) 기기는 기존 40dp를 그대로 유지한다.
            val navigationBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val snackbarBottomMargin = if (navigationBarInset > 0.dp) {
                navigationBarInset + SnackbarBottomMarginAboveNavigationBar
            } else {
                SnackbarBottomMarginNoNavigationBar
            }
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = SnackbarHorizontalMargin)
                    .snackbarBottomMargin(anchorState = snackbarAnchorState, default = snackbarBottomMargin),
            ) { data -> ShellSnackbar(data = data) }
        }
    }
}

@Composable
private fun ShellSnackbar(
    data: SnackbarData,
    modifier: Modifier = Modifier,
) {
    val visuals = data.visuals
    if (visuals is MinoSnackbarVisuals) {
        LaunchedEffect(data) {
            delay(SNACKBAR_DURATION_MS)
            data.dismiss()
        }
    }
    val icon = (visuals as? MinoSnackbarVisuals)?.icon ?: MinoSnackbarIcon.Check
    MinoSnackbar(
        message = visuals.message,
        modifier = modifier.fillMaxWidth(),
        description = (visuals as? MinoSnackbarVisuals)?.description,
        leadingIcon = icon.imageVector?.let { rememberVectorPainter(it) },
        actionLabel = visuals.actionLabel,
        onActionClick = data::performAction,
        onCloseClick = if (visuals.withDismissAction) data::dismiss else null,
    )
}

private val MinoSnackbarIcon.imageVector: ImageVector?
    get() =
        when (this) {
            MinoSnackbarIcon.None -> null
            MinoSnackbarIcon.Check -> MinoIcons.Check
            MinoSnackbarIcon.Error -> MinoIcons.CircleExclamationFill
        }

/** [snackbarAnchor]가 붙은 영역이 있으면 그 위로, 없으면 [default]만큼 하단에서 띄운다. */
private fun Modifier.snackbarBottomMargin(
    anchorState: SnackbarAnchorState,
    default: Dp,
): Modifier =
    layout { measurable, constraints ->
        // 영역의 위치는 배치가 끝나야 정해진다. 여기서 읽어 위치가 바뀌어도 재구성 없이 다시 배치만 한다.
        val margin =
            anchorState.distanceFromBottom?.let { it + SnackbarAnchorSpacing.roundToPx() } ?: default.roundToPx()
        val placeable = measurable.measure(constraints.offset(vertical = -margin))
        layout(placeable.width, constraints.constrainHeight(placeable.height + margin)) { placeable.place(0, 0) }
    }

/** 스낵바가 떠 있는 시간(group-room-form spec 4장 「스낵바는 3초」). */
private const val SNACKBAR_DURATION_MS = 3000L

/** [snackbarAnchor]가 붙은 영역과 스낵바 사이의 간격(Figma 실측). */
private val SnackbarAnchorSpacing = 12.dp

private val SnackbarHorizontalMargin = 20.dp

/** 시스템 내비게이션 바가 있을 때 그 인셋 위로 띄우는 여백(Figma 실측). */
private val SnackbarBottomMarginAboveNavigationBar = 35.5.dp

/** 시스템 내비게이션 바가 없을 때(제스처 인셋 0) 화면 하단에서 띄우는 여백. */
private val SnackbarBottomMarginNoNavigationBar = 40.dp
