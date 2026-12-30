package team.mino.feature.roomform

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
 * `:feature:roomform`의 진입 컴포저블. Activity가 여는 것은 이 셸이다.
 *
 * 진입 인자(편집 대상·온보딩 여부)는 시작 라우트([RoomForm])에 실려 들어오므로 셸은
 * [startDestination]을 그대로 흘려보낸다.
 *
 * 폼이 끝났다는 신호도 해석하지 않고 그대로 올려보낸다 — [RoomFormOutcome]을 결과로 옮기는 것은
 * `RoomFormActivity` 한 곳이 한다.
 *
 * 창이 투명하므로 폼의 불투명 배경은 [MinoScaffold]의 기본 배경색이 그린다. 폼을 열기로 정해지기 전에는
 * 이 셸을 띄우지 않아 아래 화면이 그대로 비친다.
 *
 * `Scaffold`와 인셋은 이 셸이 소유한다. 화면은 [MinoScaffold]가 계산한 영역 안만 그리므로
 * 하단 액션 영역은 별도의 `navigationBarsPadding()`을 얹지 않는다(feature-module.md 4장).
 */
@Composable
internal fun RoomFormShell(
    startDestination: Route,
    loginNotice: LoginNotice?,
    onFinish: (RoomFormOutcome) -> Unit,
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
            modifier = Modifier.padding(innerPadding),
        )
    }
}
