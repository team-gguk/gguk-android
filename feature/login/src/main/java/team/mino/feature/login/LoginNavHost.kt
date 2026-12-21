package team.mino.feature.login

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import team.mino.core.navigation.screen.MinoNavHost
import team.mino.core.navigation.screen.screen
import team.mino.feature.login.main.screen.LoginRoute

/**
 * 화면이 하나이고 내부 전환도 진입 인자도 없지만 그래프는 둔다 — 화면 조회 로깅이
 * `navController`의 백스택 엔트리에 붙어 있다(feature-module.md 4장).
 */
@Composable
internal fun LoginNavHost(
    navController: NavHostController,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MinoNavHost(
        navController = navController,
        startDestination = LoginMain,
        modifier = modifier,
    ) {
        screen<LoginMain> {
            LoginRoute(onFinish = onFinish)
        }
    }
}
