package team.mino.feature.login

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.compose.rememberNavController
import team.mino.core.analytics.screen.TrackScreenViews
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.common.ui.scaffold.MinoScaffold
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.feature.login.auth.SocialLoginOutcome
import team.mino.feature.login.main.model.LoginEntry
import team.mino.feature.login.main.vm.LoginSideEffect

/**
 * `:feature:login`의 진입 컴포저블. Activity가 여는 것은 이 셸이다.
 *
 * 창이 투명하므로 전체 화면으로 열 때의 불투명 배경은 셸이 그린다. 시트로 열 때는 아래 화면이 비친다.
 *
 * @param onFinish 쓸 수 있는 세션이 생겼다. 로그인했으면 그 결과를, 둘러보기를 골랐으면 `null`을 준다.
 * @param onLinkFinish 수단 추가를 마쳤다. 이미 연결돼 있었으면 `null`을 준다.
 * @param onCancel 로그인하지 않고 돌아간다.
 */
@Composable
internal fun LoginShell(
    startDestination: LoginMain,
    requestIdToken: suspend (SocialProvider) -> SocialLoginOutcome,
    onFinish: (LoginSideEffect.FinishWithLogin?) -> Unit,
    onLinkFinish: (SocialProvider?) -> Unit,
    onCancel: () -> Unit,
    onMoveToBackground: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    TrackScreenViews(navController)

    val isSheet = LoginEntry.from(startDestination.entry).sheetPurpose != null
    MinoScaffold(
        modifier = modifier,
        containerColor =
            if (isSheet) Color.Transparent else MinoAndroidTheme.colors.backgroundElevatedAlternative,
    ) { innerPadding ->
        LoginNavHost(
            navController = navController,
            startDestination = startDestination,
            requestIdToken = requestIdToken,
            onFinish = onFinish,
            onLinkFinish = onLinkFinish,
            onCancel = onCancel,
            onMoveToBackground = onMoveToBackground,
            modifier = Modifier.padding(innerPadding),
        )
    }
}
