package team.mino.feature.onboarding.login.screen

import androidx.compose.runtime.Composable
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.util.preview.UiModePreviews

/*
 * LoginScreen의 렌더 프리뷰. 갈래가 없는 화면이라 장이 하나다.
 */

@UiModePreviews
@Composable
private fun LoginScreenPreview() {
    MinoAndroidAppTheme {
        LoginScreen(onIntent = {})
    }
}
