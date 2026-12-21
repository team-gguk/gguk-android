package team.mino.feature.login

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import team.mino.core.analytics.screen.TrackScreenViews
import team.mino.core.common.ui.scaffold.MinoScaffold

/** `:feature:login`의 진입 컴포저블. Activity가 여는 것은 이 셸이다. */
@Composable
internal fun LoginShell(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    TrackScreenViews(navController)

    MinoScaffold(modifier = modifier) { innerPadding ->
        LoginNavHost(
            navController = navController,
            onFinish = onFinish,
            modifier = Modifier.padding(innerPadding),
        )
    }
}
