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
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
 * @param isInProgress 로그인이 도는 중인지. 켜져 있으면 로그인 버튼과 닫기(하단 버튼·딤 탭·끌어내리기·뒤로가기)를
 *  모두 무시한다. 시작하자마자 켠다.
 * @param loadingProvider 버튼에 진행 표시를 그릴 수단. 표시를 늦출 수 있게 [isInProgress]와 나눴다.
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
    isInProgress: Boolean = false,
    loadingProvider: SocialProvider? = null,
    providers: List<SocialProvider> = SocialProvider.entries,
) {
    val currentIsInProgress by rememberUpdatedState(isInProgress)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !currentIsInProgress },
    )
    ModalBottomSheet(
        // 뒤로가기는 confirmValueChange가 막아도 이 콜백까지 온다.
        onDismissRequest = { if (!currentIsInProgress) onDismissRequest() },
        modifier = modifier,
        sheetState = sheetState,
        shape = SheetShape,
        containerColor = MinoAndroidTheme.colors.backgroundElevatedNormal,
        scrimColor = MinoAndroidTheme.colors.materialDimmer,
        dragHandle = { SheetHandle() },
    ) {
        LoginSheetContent(
            purpose = purpose,
            // 닫히는 중에 로그인이 시작되면 시트 없이 진행 상태만 남는다.
            onSocialLoginClick = { if (sheetState.targetValue != SheetValue.Hidden) onSocialLoginClick(it) },
            onDismissRequest = onDismissRequest,
            snackbarHostState = snackbarHostState,
            isInProgress = isInProgress,
            loadingProvider = loadingProvider,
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
    isInProgress: Boolean = false,
    loadingProvider: SocialProvider? = null,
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
            style = MinoAndroidTheme.typography.body2NormalMedium,
            color = DescriptionColor,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(DescriptionButtonsSpacing))
        Column(verticalArrangement = Arrangement.spacedBy(ButtonSpacing)) {
            providers.forEach { provider ->
                SocialLoginButton(
                    provider = provider,
                    onClick = { onSocialLoginClick(provider) },
                    enabled = !isInProgress,
                    isLoading = provider == loadingProvider,
                )
            }
        }
        Spacer(Modifier.height(ButtonsDismissSpacing))
        Text(
            text = stringResource(purpose.dismissLabel),
            style = MinoAndroidTheme.typography.body1NormalBold,
            color = MinoAndroidTheme.colors.labelAlternative,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .rippleSingleClickable(enabled = !isInProgress, onClick = onDismissRequest)
                .padding(horizontal = 7.dp, vertical = 4.dp),
        )
        // 이미 회원인 사용자가 수단만 더하는 맥락에는 약관 안내가 필요 없다.
        if (purpose != LoginSheetPurpose.AddMethod) {
            LoginTermsNotice(Modifier.padding(top = DismissTermsSpacing))
        }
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

private val SheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
private val HandleWidth = 40.dp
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
private val DismissTermsSpacing = 12.dp

// Figma raw #7C7E85 — 같은 값의 토큰이 없다.
private val DescriptionColor = Color(0xFF7C7E85)

@Composable
private fun LoginSheetPreviewFrame(
    purpose: LoginSheetPurpose,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState? = null,
    loadingProvider: SocialProvider? = null,
) {
    MinoAndroidAppTheme {
        Column(
            modifier = modifier.background(MinoAndroidTheme.colors.backgroundElevatedNormal, SheetShape),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SheetHandle()
            LoginSheetContent(
                purpose = purpose,
                onSocialLoginClick = {},
                onDismissRequest = {},
                snackbarHostState = snackbarHostState,
                isInProgress = loadingProvider != null,
                loadingProvider = loadingProvider,
            )
        }
    }
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginSheetCreateRoomPreview() {
    LoginSheetPreviewFrame(purpose = LoginSheetPurpose.CreateRoom)
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginSheetSignInOrSignUpPreview() {
    LoginSheetPreviewFrame(purpose = LoginSheetPurpose.SignInOrSignUp)
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginSheetAddMethodPreview() {
    LoginSheetPreviewFrame(purpose = LoginSheetPurpose.AddMethod)
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginSheetLoadingPreview() {
    LoginSheetPreviewFrame(purpose = LoginSheetPurpose.SignInOrSignUp, loadingProvider = SocialProvider.Kakao)
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun LoginSheetFailurePreview() {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { snackbarHostState.showSnackbar("로그인하지 못했어요") }
    LoginSheetPreviewFrame(purpose = LoginSheetPurpose.SignInOrSignUp, snackbarHostState = snackbarHostState)
}
