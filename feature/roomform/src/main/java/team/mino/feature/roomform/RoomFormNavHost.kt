package team.mino.feature.roomform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import team.mino.core.navigation.screen.MinoNavHost
import team.mino.core.navigation.screen.Route
import team.mino.core.navigation.screen.screen
import team.mino.feature.roomform.entry.model.LoginNotice
import team.mino.feature.roomform.form.screen.RoomFormRoute
import team.mino.feature.roomform.form.vm.RoomFormOutcome

/** 화면은 폼 하나지만, 진입 인자의 복원과 화면 조회 기록이 NavHost에 딸려 오므로 그래프를 둔다. */
@Composable
internal fun RoomFormNavHost(
    navController: NavHostController,
    startDestination: Route,
    loginNotice: LoginNotice?,
    onFinish: (RoomFormOutcome) -> Unit,
    onMoveToBackground: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MinoNavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        screen<RoomForm> {
            RoomFormRoute(
                loginNotice = loginNotice,
                onFinish = onFinish,
                onMoveToBackground = onMoveToBackground,
            )
        }
    }
}
