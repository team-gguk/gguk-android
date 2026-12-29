package team.mino.feature.login.main.screen

import androidx.compose.runtime.Composable
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.core.errorhandling.MinoDomainException
import team.mino.feature.login.main.vm.LoginUiState
import java.io.IOException

/*
 * LoginScreen의 렌더 프리뷰. 기본 화면과 둘러보기 실패의 두 갈래를 한 장씩 둔다.
 */

@UiModePreviews
@Composable
private fun LoginScreenPreview() {
    MinoAndroidAppTheme {
        LoginScreen(state = LoginUiState(), onIntent = {})
    }
}

@UiModePreviews
@Composable
private fun LoginScreenBrowseNetworkErrorPreview() {
    MinoAndroidAppTheme {
        LoginScreen(
            state = LoginUiState(browseError = MinoDomainException.Network(IOException())),
            onIntent = {},
        )
    }
}

@UiModePreviews
@Composable
private fun LoginScreenBrowseTemporaryErrorPreview() {
    MinoAndroidAppTheme {
        LoginScreen(
            state = LoginUiState(browseError = MinoDomainException.Http(code = 500, cause = IOException())),
            onIntent = {},
        )
    }
}
