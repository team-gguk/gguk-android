package team.mino.feature.roomform.form.screen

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
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import team.mino.core.domain.model.RoomColor
import team.mino.core.domain.model.RoomNameValidation
import team.mino.feature.roomform.R
import team.mino.feature.roomform.form.model.RoomFormMode
import team.mino.feature.roomform.form.vm.RoomFormUiState
import team.mino.feature.roomform.form.vm.RoomFormValues

/*
 * RoomFormScreen의 상태별 렌더 프리뷰.
 *
 * 화면은 stateless라 상태를 직접 만들어 넘긴다. CTA 활성 여부는 RoomFormUiState가 이름 판정에서
 * 계산하므로 여기서는 그 계산을 흉내 내지 않고 입력값과 판정만 짝을 맞춰 둔다.
 *
 * 방 설명은 화면 밖(Route)이 소유하는 편집 버퍼라, 프리뷰도 같은 자리에서 만들어 넘긴다.
 */

/** 생성으로 막 들어온 폼. 세 입력이 모두 비었고 CTA가 잠겨 있되, 이름 필드는 오류로 그려지지 않는다. */
@UiModePreviews
@Composable
private fun RoomFormScreenEmptyPreview() {
    RoomFormScreenPreviewContainer(RoomFormUiState())
}

/** 이름·설명·색을 모두 채운 폼. 이름이 유효해져 CTA가 열린다. */
@UiModePreviews
@Composable
private fun RoomFormScreenFilledPreview() {
    RoomFormScreenPreviewContainer(
        RoomFormUiState(
            values = FILLED_VALUES,
            nameValidation = RoomNameValidation.Valid,
        ),
    )
}

/**
 * 기존 방을 열어 편집하는 폼. 상단 타이틀과 CTA 라벨이 생성과 갈린다.
 *
 * 진입 스냅샷이 현재 값과 같아 아직 변경이 없는 시점이다.
 */
@UiModePreviews
@Composable
private fun RoomFormScreenEditPreview() {
    RoomFormScreenPreviewContainer(
        RoomFormUiState(
            mode = RoomFormMode.Edit(roomId = EDIT_ROOM_ID),
            values = EDIT_VALUES,
            initial = EDIT_VALUES,
            nameValidation = RoomNameValidation.Valid,
        ),
    )
}

/**
 * 비회원이 생성 CTA를 눌러 로그인 시트가 올라온 상태(Figma `014-1a`). 시트는 별도 창이라 프리뷰에서
 * 렌더링되지 않으므로, 딤과 시트 본체를 폼 위에 직접 겹쳐 재현한다.
 */
@UiModePreviews
@Composable
private fun RoomFormScreenLoginSheetPreview() {
    RoomFormScreenPreviewContainer(
        RoomFormUiState(
            values = FILLED_VALUES,
            nameValidation = RoomNameValidation.Valid,
            isLoginSheetVisible = true,
        ),
    ) {
        LoginSheetOverlay()
    }
}

/**
 * 로그인에 실패해 시트를 유지한 채 안내가 뜬 상태(Figma `014-1a` 로그인 실패).
 * 안내는 시트 안 맨 위에 그려진다. 프리뷰에서 안내가 보이지 않으면 인터랙티브 모드로 열면 나타난다.
 */
@UiModePreviews
@Composable
private fun RoomFormScreenLoginFailedPreview() {
    val message = stringResource(R.string.roomform_login_failed)
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { snackbarHostState.showSnackbar(message) }
    RoomFormScreenPreviewContainer(
        RoomFormUiState(
            values = FILLED_VALUES,
            nameValidation = RoomNameValidation.Valid,
            isLoginSheetVisible = true,
        ),
    ) {
        LoginSheetOverlay(snackbarHostState = snackbarHostState)
    }
}

@Composable
private fun BoxScope.LoginSheetOverlay(snackbarHostState: SnackbarHostState? = null) {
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
            purpose = LoginSheetPurpose.CreateRoom,
            onSocialLoginClick = {},
            onDismissRequest = {},
            snackbarHostState = snackbarHostState,
        )
    }
}

@Composable
private fun RoomFormScreenPreviewContainer(
    state: RoomFormUiState,
    modifier: Modifier = Modifier,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    MinoAndroidAppTheme {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MinoAndroidTheme.colors.backgroundNormalNormal),
        ) {
            RoomFormScreen(
                state = state,
                descriptionState = rememberTextFieldState(state.values.description),
                onIntent = {},
            )
            overlay()
        }
    }
}

private val FILLED_VALUES = RoomFormValues(
    name = "민호야 잘하자",
    description = "팀 회식 장소 모음",
    color = RoomColor.CYAN,
)

// 편집 장은 값을 달리 준다. 채운 폼과 같은 그림이 두 번 나오면 무엇이 달라졌는지 보이지 않는다.
private val EDIT_VALUES = RoomFormValues(
    name = "주말 산책 코스",
    description = "걷기 좋은 길만 모아요",
    color = RoomColor.LIME,
)

private const val EDIT_ROOM_ID = "room-1"
