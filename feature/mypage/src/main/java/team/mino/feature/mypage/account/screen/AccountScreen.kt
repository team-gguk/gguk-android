package team.mino.feature.mypage.account.screen

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import team.mino.core.designsystem.component.button.ButtonSize
import team.mino.core.designsystem.component.button.ButtonStyle
import team.mino.core.designsystem.component.button.MinoButton
import team.mino.core.designsystem.component.topnavigation.MinoTopNavigation
import team.mino.core.designsystem.foundation.icons.MinoIcons
import team.mino.core.designsystem.foundation.icons.icons.ChevronRight
import team.mino.core.designsystem.foundation.icons.icons.LogoApple
import team.mino.core.designsystem.foundation.icons.icons.Plus
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.modifier.clickable.rippleSingleClickable
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.core.domain.model.LoginMethod
import team.mino.core.errorhandling.MinoDomainException
import team.mino.feature.mypage.R
import team.mino.feature.mypage.account.component.AccountConfirmDialog
import team.mino.feature.mypage.account.vm.AccountDialog
import team.mino.feature.mypage.account.vm.AccountIntent
import team.mino.feature.mypage.account.vm.AccountUiState
import team.mino.core.common.ui.R as CommonUiR

@Composable
internal fun AccountScreen(
    state: AccountUiState,
    onIntent: (AccountIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            MinoTopNavigation(
                title = stringResource(R.string.mypage_account_title),
                onBackClick = { onIntent(AccountIntent.OnBackClick) },
            )
            HorizontalDivider(
                thickness = AccountScreenTokens.TopDividerThickness,
                color = MinoAndroidTheme.colors.lineNormalNeutral,
            )
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                LoginMethodSection(state = state, onIntent = onIntent)
                HorizontalDivider(
                    thickness = AccountScreenTokens.SectionDividerThickness,
                    color = MinoAndroidTheme.colors.lineNormalAlternative,
                )
                Column(modifier = Modifier.padding(top = AccountScreenTokens.MenuTopPadding)) {
                    MenuRow(
                        label = stringResource(R.string.mypage_account_sign_out),
                        color = MinoAndroidTheme.colors.labelNeutral,
                        onClick = { onIntent(AccountIntent.OnSignOutClick) },
                    )
                    MenuRow(
                        label = stringResource(R.string.mypage_account_withdraw),
                        color = MinoAndroidTheme.colors.labelAlternative,
                        onClick = { onIntent(AccountIntent.OnWithdrawClick) },
                    )
                }
            }
        }

        AccountDialogContent(state = state, onIntent = onIntent)
    }
}

@Composable
private fun LoginMethodSection(
    state: AccountUiState,
    onIntent: (AccountIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(
            start = AccountScreenTokens.HorizontalPadding,
            end = AccountScreenTokens.HorizontalPadding,
            top = AccountScreenTokens.SectionTopPadding,
            bottom = AccountScreenTokens.SectionBottomPadding,
        ),
    ) {
        Text(
            text = stringResource(R.string.mypage_account_methods_title),
            style = MinoAndroidTheme.typography.headline2Bold,
            color = MinoAndroidTheme.colors.labelNormal,
        )
        Spacer(Modifier.height(AccountScreenTokens.TitleDescriptionSpacing))
        Text(
            text = stringResource(R.string.mypage_account_methods_description),
            style = MinoAndroidTheme.typography.label1NormalRegular,
            color = MinoAndroidTheme.colors.labelAlternative,
        )
        Spacer(Modifier.height(AccountScreenTokens.SectionSpacing))
        if (state.loadError != null) {
            LoadFailedContent(onRetryClick = { onIntent(AccountIntent.OnRetryClick) })
        } else {
            LoginMethodList(state = state, onIntent = onIntent)
        }
    }
}

@Composable
private fun LoginMethodList(
    state: AccountUiState,
    onIntent: (AccountIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(AccountScreenTokens.MethodSpacing)) {
        state.loginMethods.forEach { method ->
            LoginMethodRow(
                method = method,
                canUnlink = state.canUnlink,
                onUnlinkClick = { onIntent(AccountIntent.OnUnlinkClick(method)) },
            )
        }
        // 연결할 수단이 남아 있지 않으면 행을 감춘다.
        if (state.addableProviders.isNotEmpty()) {
            HorizontalDivider(color = MinoAndroidTheme.colors.lineNormalAlternative)
            AddMethodRow(onClick = { onIntent(AccountIntent.OnAddMethodClick) })
        }
    }
}

@Composable
private fun LoadFailedContent(
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = AccountScreenTokens.LoadFailedVerticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AccountScreenTokens.LoadFailedSpacing),
    ) {
        Text(
            text = stringResource(R.string.mypage_account_methods_load_failed),
            style = MinoAndroidTheme.typography.label1NormalRegular,
            color = MinoAndroidTheme.colors.labelAlternative,
            textAlign = TextAlign.Center,
        )
        MinoButton(
            text = stringResource(R.string.mypage_account_retry),
            onClick = onRetryClick,
            size = ButtonSize.Small,
            style = ButtonStyle.OutlinedAssistive,
        )
    }
}

@Composable
private fun LoginMethodRow(
    method: LoginMethod,
    canUnlink: Boolean,
    onUnlinkClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(AccountScreenTokens.MethodRowHeight),
        horizontalArrangement = Arrangement.spacedBy(AccountScreenTokens.IconSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LoginMethodLogo(method = method)
        Text(
            text = stringResource(method.nameRes),
            style = MinoAndroidTheme.typography.body2NormalBold,
            color = MinoAndroidTheme.colors.labelNormal,
            modifier = Modifier.weight(1f),
        )
        MinoButton(
            text = stringResource(R.string.mypage_account_unlink),
            onClick = onUnlinkClick,
            enabled = canUnlink,
            size = ButtonSize.Small,
            style = ButtonStyle.OutlinedAssistive,
        )
    }
}

@Composable
private fun LoginMethodLogo(
    method: LoginMethod,
    modifier: Modifier = Modifier,
) {
    val background =
        when (method) {
            LoginMethod.KAKAO -> Modifier.background(KakaoYellow)
            LoginMethod.GOOGLE, LoginMethod.APPLE ->
                Modifier
                    .background(MinoAndroidTheme.colors.backgroundNormalNormal)
                    .border(
                        AccountScreenTokens.LogoBorderWidth,
                        MinoAndroidTheme.colors.lineNormalNeutral,
                        CircleShape,
                    )
        }
    Box(
        modifier = modifier
            .size(AccountScreenTokens.LogoContainerSize)
            .clip(CircleShape)
            .then(background),
        contentAlignment = Alignment.Center,
    ) {
        val logoModifier = Modifier.size(AccountScreenTokens.LogoSize)
        when (method) {
            LoginMethod.KAKAO ->
                Image(painterResource(CommonUiR.drawable.ic_logo_kakao), contentDescription = null, logoModifier)
            LoginMethod.GOOGLE ->
                Image(painterResource(CommonUiR.drawable.ic_logo_google), contentDescription = null, logoModifier)
            LoginMethod.APPLE ->
                Icon(
                    imageVector = MinoIcons.LogoApple,
                    contentDescription = null,
                    modifier = logoModifier,
                    tint = MinoAndroidTheme.colors.labelNormal,
                )
        }
    }
}

@Composable
private fun AddMethodRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(AccountScreenTokens.AddRowHeight)
            .rippleSingleClickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(AccountScreenTokens.IconSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(AccountScreenTokens.LogoContainerSize)
                .clip(CircleShape)
                .background(MinoAndroidTheme.colors.fillNormal),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = MinoIcons.Plus,
                contentDescription = null,
                tint = MinoAndroidTheme.colors.labelNormal,
                modifier = Modifier.size(AccountScreenTokens.LogoSize),
            )
        }
        Text(
            text = stringResource(R.string.mypage_account_add_method),
            style = MinoAndroidTheme.typography.body2NormalBold,
            color = MinoAndroidTheme.colors.labelNormal,
        )
    }
}

@Composable
private fun MenuRow(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(AccountScreenTokens.MenuRowHeight)
            .rippleSingleClickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = AccountScreenTokens.HorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MinoAndroidTheme.typography.body1ReadingRegular,
            color = color,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = MinoIcons.ChevronRight,
            contentDescription = null,
            tint = MinoAndroidTheme.colors.labelAssistive,
            modifier = Modifier.size(
                width = AccountScreenTokens.ChevronWidth,
                height = AccountScreenTokens.ChevronHeight,
            ),
        )
    }
}

@Composable
private fun AccountDialogContent(
    state: AccountUiState,
    onIntent: (AccountIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val title: String
    val message: String
    val confirmLabel: String
    when (val dialog = state.dialog) {
        is AccountDialog.Unlink -> {
            val name = stringResource(dialog.method.nameRes)
            title = stringResource(R.string.mypage_account_unlink_dialog_title, name)
            message = stringResource(R.string.mypage_account_unlink_dialog_message, name)
            confirmLabel = stringResource(R.string.mypage_account_unlink)
        }

        AccountDialog.SignOut -> {
            title = stringResource(R.string.mypage_account_sign_out_dialog_title)
            message = stringResource(R.string.mypage_account_sign_out_dialog_message)
            confirmLabel = stringResource(R.string.mypage_account_sign_out)
        }

        null -> return
    }
    AccountConfirmDialog(
        title = title,
        message = message,
        confirmLabel = confirmLabel,
        onConfirm = { onIntent(AccountIntent.OnDialogConfirmed) },
        onDismiss = { onIntent(AccountIntent.OnDialogDismissed) },
        modifier = modifier,
        enabled = !state.isProcessing,
        isLoading = state.isProgressVisible,
    )
}

@get:StringRes
internal val LoginMethod.nameRes: Int
    get() =
        when (this) {
            LoginMethod.KAKAO -> R.string.mypage_account_kakao
            LoginMethod.GOOGLE -> R.string.mypage_account_google
            LoginMethod.APPLE -> R.string.mypage_account_apple
        }

// 카카오 브랜드 색 — 디자인 시스템 토큰이 없다.
private val KakaoYellow = Color(0xFFFEE500)

private object AccountScreenTokens {
    val HorizontalPadding = 20.dp
    val TopDividerThickness = 0.5.dp
    val SectionTopPadding = 20.dp
    val SectionBottomPadding = 28.dp
    val SectionDividerThickness = 12.dp
    val TitleDescriptionSpacing = 4.dp
    val SectionSpacing = 16.dp
    val MethodRowHeight = 58.dp
    val MethodSpacing = 8.dp
    val LogoContainerSize = 24.dp
    val LogoBorderWidth = 0.6.dp
    val LogoSize = 14.4.dp
    val IconSpacing = 12.dp
    val AddRowHeight = 52.dp
    val MenuTopPadding = 12.dp
    val MenuRowHeight = 44.dp
    val ChevronWidth = 22.dp
    val ChevronHeight = 24.dp

    // 조회 실패 자리는 대조할 디자인이 없다.
    val LoadFailedVerticalPadding = 12.dp
    val LoadFailedSpacing = 16.dp
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun AccountScreenPreview() {
    MinoAndroidAppTheme {
        AccountScreen(
            state = AccountUiState(loginMethods = listOf(LoginMethod.KAKAO)),
            onIntent = {},
        )
    }
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun AccountScreenAllConnectedPreview() {
    MinoAndroidAppTheme {
        AccountScreen(
            state = AccountUiState(loginMethods = LoginMethod.entries),
            onIntent = {},
        )
    }
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun AccountScreenLoadingPreview() {
    MinoAndroidAppTheme {
        AccountScreen(
            state = AccountUiState(),
            onIntent = {},
        )
    }
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun AccountScreenLoadFailedPreview() {
    MinoAndroidAppTheme {
        AccountScreen(
            state = AccountUiState(loadError = MinoDomainException.Network(Throwable())),
            onIntent = {},
        )
    }
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun AccountScreenSignOutDialogPreview() {
    MinoAndroidAppTheme {
        AccountScreen(
            state = AccountUiState(loginMethods = listOf(LoginMethod.KAKAO), dialog = AccountDialog.SignOut),
            onIntent = {},
        )
    }
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun AccountScreenSigningOutPreview() {
    MinoAndroidAppTheme {
        AccountScreen(
            state = AccountUiState(
                loginMethods = listOf(LoginMethod.KAKAO),
                dialog = AccountDialog.SignOut,
                isProcessing = true,
                isProgressVisible = true,
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun AccountScreenTwoConnectedPreview() {
    MinoAndroidAppTheme {
        AccountScreen(
            state = AccountUiState(loginMethods = listOf(LoginMethod.KAKAO, LoginMethod.GOOGLE)),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun AccountScreenUnlinkDialogPreview() {
    MinoAndroidAppTheme {
        AccountScreen(
            state = AccountUiState(
                loginMethods = listOf(LoginMethod.KAKAO, LoginMethod.GOOGLE),
                dialog = AccountDialog.Unlink(LoginMethod.KAKAO),
            ),
            onIntent = {},
        )
    }
}

@Preview
@Composable
private fun AccountScreenUnlinkingPreview() {
    MinoAndroidAppTheme {
        AccountScreen(
            state = AccountUiState(
                loginMethods = listOf(LoginMethod.KAKAO, LoginMethod.GOOGLE),
                dialog = AccountDialog.Unlink(LoginMethod.KAKAO),
                isProcessing = true,
                isProgressVisible = true,
            ),
            onIntent = {},
        )
    }
}
