package team.mino.feature.login

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.navigation.screen.MinoNavHost
import team.mino.core.navigation.screen.screen
import team.mino.feature.login.auth.SocialLoginOutcome
import team.mino.feature.login.main.screen.LoginRoute
import team.mino.feature.login.main.vm.LoginSideEffect

/**
 * 화면이 하나이고 내부 전환도 없지만 그래프는 둔다 — 화면 조회 로깅이 `navController`의 백스택
 * 엔트리에 붙어 있다(feature-module.md 4장).
 */
@Composable
internal fun LoginNavHost(
    navController: NavHostController,
    startDestination: LoginMain,
    requestIdToken: suspend (SocialProvider) -> SocialLoginOutcome,
    onFinish: (LoginSideEffect.FinishWithLogin?) -> Unit,
    onLinkFinish: (SocialProvider?) -> Unit,
    onCancel: () -> Unit,
    onMoveToBackground: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MinoNavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        screen<LoginMain> {
            LoginRoute(
                requestIdToken = requestIdToken,
                onFinish = onFinish,
                onLinkFinish = onLinkFinish,
                onCancel = onCancel,
                onMoveToBackground = onMoveToBackground,
            )
        }
    }
}
