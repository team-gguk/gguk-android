package team.mino.feature.splash.main.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import team.mino.core.common.ui.component.login.LoginSheetContent
import team.mino.core.common.ui.component.login.LoginSheetPurpose
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.feature.splash.R

/*
 * SplashScreen의 렌더 프리뷰.
 *
 * 브랜드 레이어는 상태를 받지 않아 갈래가 없고, 그 위에 얹히는 스피너·토스트가 각각 한 장씩이다.
 * 셸이 깔아 주는 배경은 프리뷰에 없으므로 컨테이너가 같은 토큰으로 대신 깐다.
 */

/** 진입부터 전환까지 내내 같은 모습인 브랜드 레이어. */
@UiModePreviews
@Composable
private fun SplashScreenPreview() {
    SplashScreenPreviewContainer()
}

/** 최소 노출이 끝나도 진입 지점이 확보되지 않아 스피너가 올라온 상태. */
@UiModePreviews
@Composable
private fun SplashScreenSpinnerPreview() {
    SplashScreenPreviewContainer(isSpinnerVisible = true)
}

/** 오류를 알리는 토스트가 떠 있는 상태. 브랜드 레이어는 그대로 남는다. */
@UiModePreviews
@Composable
private fun SplashScreenToastPreview() {
    SplashScreenPreviewContainer(toastMessage = stringResource(R.string.splash_error_network))
}

/**
 * 초대 링크로 들어온 기존 유저에게 공동방 참여 로그인 시트가 올라온 상태(Figma `009-2`).
 * 시트는 별도 창이라 프리뷰에서 렌더링되지 않으므로, 딤과 시트 본체를 화면 위에 직접 겹쳐 재현한다.
 */
@UiModePreviews
@Composable
private fun SplashScreenLoginSheetPreview(modifier: Modifier = Modifier) {
    SplashScreenPreviewContainer(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.52f)),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    MinoAndroidTheme.colors.backgroundElevatedNormal,
                    RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 24.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .background(MinoAndroidTheme.colors.lineSolidNormal, RoundedCornerShape(2.dp)),
            )
            LoginSheetContent(
                purpose = LoginSheetPurpose.JoinRoom,
                onSocialLoginClick = {},
                onDismissRequest = {},
            )
        }
    }
}

@Composable
private fun SplashScreenPreviewContainer(
    modifier: Modifier = Modifier,
    isSpinnerVisible: Boolean = false,
    toastMessage: String? = null,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    MinoAndroidAppTheme {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MinoAndroidTheme.colors.backgroundNormalNormal),
        ) {
            SplashScreen(isSpinnerVisible = isSpinnerVisible, toastMessage = toastMessage)
            overlay()
        }
    }
}
