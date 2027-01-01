package team.mino.feature.roomform

import android.content.res.Resources
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.navigation.compose.rememberNavController
import team.mino.core.analytics.screen.TrackScreenViews
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.common.ui.scaffold.LocalSnackbarHostState
import team.mino.core.common.ui.scaffold.MinoScaffold
import team.mino.core.common.ui.scaffold.MinoSnackbarIcon
import team.mino.core.common.ui.scaffold.MinoSnackbarVisuals
import team.mino.core.domain.model.LoginAccountKind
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
        LoginNoticeEffect(notice = loginNotice)
        RoomFormNavHost(
            navController = navController,
            startDestination = startDestination,
            onFinish = onFinish,
            onMoveToBackground = onMoveToBackground,
            modifier = Modifier
                .padding(innerPadding)
                // 알리지 않으면 폼이 키보드를 피할 때 하단 시스템 바의 높이를 한 번 더 뺀다.
                .consumeWindowInsets(innerPadding),
        )
    }
}

/** 로그인 완료를 한 번 알린다. 화면이 다시 만들어져도 되풀이하지 않는다. */
@Composable
internal fun LoginNoticeEffect(notice: LoginNotice?) {
    val snackbarHostState = LocalSnackbarHostState.current
    val resources = LocalResources.current
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(notice) {
        if (notice == null || shown) return@LaunchedEffect
        shown = true
        snackbarHostState.showSnackbar(notice.toSnackbarVisuals(resources))
    }
}

/** 이미 쓰던 계정인지 확인하지 못했으면 첫째 줄만 보인다. */
private fun LoginNotice.toSnackbarVisuals(resources: Resources): MinoSnackbarVisuals {
    val providerName =
        resources.getString(
            when (provider) {
                SocialProvider.Kakao -> R.string.roomform_login_provider_kakao
                SocialProvider.Google -> R.string.roomform_login_provider_google
            },
        )
    return MinoSnackbarVisuals(
        message = resources.getString(R.string.roomform_login_succeeded, providerName),
        description =
            when (accountKind) {
                LoginAccountKind.NEW -> resources.getString(R.string.roomform_login_new_account)
                LoginAccountKind.EXISTING -> resources.getString(R.string.roomform_login_existing_account)
                LoginAccountKind.UNKNOWN -> null
            },
        icon = MinoSnackbarIcon.None,
    )
}
