package team.mino.core.common.ui.component.login

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import team.mino.core.common.ui.R
import team.mino.core.designsystem.component.snackbar.MinoSnackbar
import team.mino.core.designsystem.foundation.icons.MinoIcons
import team.mino.core.designsystem.foundation.icons.icons.CircleExclamation
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.modifier.clickable.rippleSingleClickable
import team.mino.core.designsystem.util.preview.UiModePreviews

/**
 * 로그인 시트가 뜨는 맥락. 맥락마다 제목·설명과 하단 닫기 문구가 갈린다.
 *
 * 닫기 문구는 로그인을 미룰 수 있는 맥락("나중에 할게요")과 하던 일을 접는 맥락("취소")으로 나뉜다.
 */
enum class LoginSheetPurpose(
    @StringRes val title: Int,
    @StringRes val description: Int,
    @StringRes val dismissLabel: Int,
) {
    CreateRoom(
        R.string.login_sheet_create_room_title,
        R.string.login_sheet_create_room_description,
        R.string.login_sheet_later,
    ),
    JoinRoom(
        R.string.login_sheet_join_room_title,
        R.string.login_sheet_join_room_description,
        R.string.login_sheet_later,
    ),
    SignInOrSignUp(
        R.string.login_sheet_sign_in_title,
        R.string.login_sheet_sign_in_description,
        R.string.login_sheet_later,
    ),
    AddMethod(
        R.string.login_sheet_add_method_title,
        R.string.login_sheet_add_method_description,
        R.string.login_sheet_cancel,
    ),
}

/**
 * 소셜 로그인 바텀시트(Figma `Login Sheet`). 열림 여부를 들지 않는다 — 호출부가 띄울 때만 부른다.
 *
 * 로그인을 수행하지 않는다. 버튼 눌림은 [onSocialLoginClick]으로, 닫기(하단 버튼·딤 탭·뒤로가기)는
 * [onDismissRequest]로 올린다. 결과에 따른 시트 유지·닫힘은 호출부가 정한다.
 *
 * @param snackbarHostState 시트 안에 띄울 안내(로그인 실패 등)의 호스트. 시트는 별도 창이라 셸의 스낵바가
 *  딤 뒤로 가려지므로, 시트가 떠 있는 동안의 안내는 이 호스트로 시트 상단에 그린다. Figma는 시트 위에 떠 있지만
 *  M3 시트 창 밖에는 그릴 수 없어 시트 안 맨 위로 둔다.
 * @param providers 버튼으로 내놓을 로그인 수단. 이미 연결한 수단을 빼야 하는 맥락(로그인 방법 추가)에서만 좁힌다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginSheet(
    purpose: LoginSheetPurpose,
    onSocialLoginClick: (SocialProvider) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState? = null,
    providers: List<SocialProvider> = SocialProvider.entries,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = SheetShape,
        containerColor = MinoAndroidTheme.colors.backgroundElevatedNormal,
        scrimColor = Color.Black.copy(alpha = SCRIM_ALPHA),
        dragHandle = { SheetHandle() },
    ) {
        LoginSheetContent(
            purpose = purpose,
            onSocialLoginClick = onSocialLoginClick,
            onDismissRequest = onDismissRequest,
            snackbarHostState = snackbarHostState,
            providers = providers,
        )
    }
}

/**
 * 시트 창 없이 그리는 본체. `ModalBottomSheet`은 별도 창이라 `@Preview`에서 렌더링되지 않으므로, 화면 위에
 * 딤과 함께 겹쳐 시트 모습을 재현하는 프리뷰가 이걸 쓴다. 실제 화면은 [LoginSheet]를 쓴다.
 */
@Composable
fun LoginSheetContent(
    purpose: LoginSheetPurpose,
    onSocialLoginClick: (SocialProvider) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState? = null,
    providers: List<SocialProvider> = SocialProvider.entries,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = ContentPadding, end = ContentPadding, bottom = BottomPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (snackbarHostState != null) {
            SnackbarHost(hostState = snackbarHostState, modifier = Modifier.padding(bottom = SnackbarBottomSpacing)) {
                MinoSnackbar(
                    message = it.visuals.message,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = rememberVectorPainter(MinoIcons.CircleExclamation),
                )
            }
        }
        Text(
            text = stringResource(purpose.title),
            style = MinoAndroidTheme.typography.title3Bold,
            color = MinoAndroidTheme.colors.labelNormal,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(TitleDescriptionSpacing))
        Text(
            text = stringResource(purpose.description),
            style = MinoAndroidTheme.typography.body1NormalMedium,
            color = DescriptionColor,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(DescriptionButtonsSpacing))
        Column(verticalArrangement = Arrangement.spacedBy(ButtonSpacing)) {
            providers.forEach { provider ->
                SocialLoginButton(provider = provider, onClick = { onSocialLoginClick(provider) })
            }
        }
        Spacer(Modifier.height(ButtonsDismissSpacing))
        Text(
            text = stringResource(purpose.dismissLabel),
            style = MinoAndroidTheme.typography.body2NormalBold,
            color = MinoAndroidTheme.colors.labelAlternative,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .rippleSingleClickable(onClick = onDismissRequest)
                .padding(horizontal = 7.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun SheetHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(top = HandleTopPadding, bottom = HandleBottomPadding)
            .width(HandleWidth)
            .height(HandleHeight)
            .background(MinoAndroidTheme.colors.lineSolidNormal, RoundedCornerShape(HandleHeight / 2)),
    )
}

private const val SCRIM_ALPHA = 0.52f

private val SheetShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
private val HandleWidth = 38.dp
private val HandleHeight = 4.dp
private val HandleTopPadding = 12.dp
private val HandleBottomPadding = 24.dp
private val ContentPadding = 20.dp
private val BottomPadding = 16.dp
private val SnackbarBottomSpacing = 12.dp
private val TitleDescriptionSpacing = 8.dp
private val DescriptionButtonsSpacing = 28.dp
private val ButtonSpacing = 8.dp
private val ButtonsDismissSpacing = 12.dp

// Figma raw #7C7E85 — 같은 값의 토큰이 없다.
private val DescriptionColor = Color(0xFF7C7E85)

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginSheetContentPreview() {
    MinoAndroidAppTheme {
        Column {
            LoginSheetPurpose.entries.forEach {
                LoginSheetContent(purpose = it, onSocialLoginClick = {}, onDismissRequest = {})
            }
        }
    }
}
