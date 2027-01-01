package team.mino.feature.roomform

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import team.mino.core.analytics.screen.TrackScreenViews
import team.mino.core.common.ui.scaffold.MinoScaffold
import team.mino.core.navigation.screen.Route
import team.mino.feature.roomform.entry.model.LoginNotice
import team.mino.feature.roomform.form.vm.RoomFormOutcome

/**
 * 폼의 셸. 창이 투명하므로 불투명한 배경은 [MinoScaffold]가 그린다.
 * 폼을 열기로 정해지기 전에는 이 셸을 띄우지 않아 아래 화면이 그대로 비친다.
 *
 * @param loginNotice 이 폼을 열려고 방금 로그인했다면 그 안내.
 */
@Composable
internal fun RoomFormShell(
    startDestination: Route,
    loginNotice: LoginNotice?,
    onFinish: (RoomFormOutcome) -> Unit,
    onMoveToBackground: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    TrackScreenViews(navController)

    MinoScaffold(modifier = modifier) { innerPadding ->
        RoomFormNavHost(
            navController = navController,
            startDestination = startDestination,
            loginNotice = loginNotice,
            onFinish = onFinish,
            onMoveToBackground = onMoveToBackground,
            modifier = Modifier
                .padding(innerPadding)
                // 알리지 않으면 폼이 키보드를 피할 때 하단 시스템 바의 높이를 한 번 더 뺀다.
                .consumeWindowInsets(innerPadding),
        )
    }
}
