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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import team.mino.core.common.ui.component.login.LoginSheet
import team.mino.core.common.ui.component.login.LoginSheetPurpose
import team.mino.core.common.ui.component.login.SocialProvider
import team.mino.core.designsystem.component.contentbadge.MinoContentBadge
import team.mino.core.designsystem.component.dialog.MinoDialog
import team.mino.core.designsystem.component.topnavigation.MinoTopNavigation
import team.mino.core.designsystem.foundation.icons.MinoIcons
import team.mino.core.designsystem.foundation.icons.icons.ChevronRight
import team.mino.core.designsystem.foundation.icons.icons.Plus
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.modifier.clickable.rippleSingleClickable
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.feature.mypage.R
import team.mino.feature.mypage.account.vm.AccountDialog
import team.mino.feature.mypage.account.vm.AccountIntent
import team.mino.feature.mypage.account.vm.AccountUiState
import team.mino.feature.mypage.nameRes
import team.mino.core.common.ui.R as CommonUiR

@Composable
internal fun AccountScreen(
    state: AccountUiState,
    onIntent: (AccountIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        MinoTopNavigation(
            title = stringResource(R.string.mypage_account_title),
            onBackClick = { onIntent(AccountIntent.OnBackClick) },
        )
        HorizontalDivider(color = MinoAndroidTheme.colors.lineNormalAlternative)
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            LoginMethodSection(state = state, onIntent = onIntent)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AccountScreenTokens.DividerStripHeight)
                    .background(MinoAndroidTheme.colors.backgroundNormalAlternative),
            )
            Column(modifier = Modifier.padding(vertical = AccountScreenTokens.MenuVerticalPadding)) {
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

    if (state.isAddSheetVisible) {
        LoginSheet(
            purpose = LoginSheetPurpose.AddMethod,
            onSocialLoginClick = { onIntent(AccountIntent.OnAddProviderClick(it)) },
            onDismissRequest = { onIntent(AccountIntent.OnAddSheetDismissed) },
            providers = state.addableProviders,
        )
    }

    state.dialog?.let { dialog ->
        AccountConfirmDialog(dialog = dialog, connectedProviders = state.connectedProviders, onIntent = onIntent)
    }
}

@Composable
private fun LoginMethodSection(
    state: AccountUiState,
    onIntent: (AccountIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.padding(AccountScreenTokens.HorizontalPadding)) {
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
        Column(verticalArrangement = Arrangement.spacedBy(AccountScreenTokens.ProviderSpacing)) {
            state.connectedProviders.forEach { provider ->
                ProviderRow(
                    provider = provider,
                    canUnlink = state.canUnlink,
                    onUnlinkClick = { onIntent(AccountIntent.OnUnlinkClick(provider)) },
                )
            }
        }
        // 연결할 수단이 남아 있지 않으면 빈 시트가 뜨므로 행을 감춘다.
        if (state.addableProviders.isNotEmpty()) {
            Spacer(Modifier.height(AccountScreenTokens.ProviderSpacing))
            HorizontalDivider(color = MinoAndroidTheme.colors.lineNormalAlternative)
            AddMethodRow(onClick = { onIntent(AccountIntent.OnAddMethodClick) })
        }
    }
}

@Composable
private fun ProviderRow(
    provider: SocialProvider,
    canUnlink: Boolean,
    onUnlinkClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(AccountScreenTokens.ProviderRowHeight),
        horizontalArrangement = Arrangement.spacedBy(AccountScreenTokens.IconSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProviderLogo(provider = provider)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(provider.nameRes),
                style = MinoAndroidTheme.typography.body2NormalMedium,
                color = MinoAndroidTheme.colors.labelNormal,
            )
            Text(
                text = stringResource(provider.emailRes),
                style = MinoAndroidTheme.typography.label1NormalRegular,
                color = MinoAndroidTheme.colors.labelAlternative,
            )
        }
        MinoContentBadge(
            text = stringResource(R.string.mypage_account_unlink),
            modifier = Modifier
                .alpha(if (canUnlink) 1f else DISABLED_ALPHA)
                .rippleSingleClickable(enabled = canUnlink, role = Role.Button, onClick = onUnlinkClick),
        )
    }
}

@Composable
private fun ProviderLogo(
    provider: SocialProvider,
    modifier: Modifier = Modifier,
) {
    val background =
        when (provider) {
            SocialProvider.Kakao -> Modifier.background(KakaoYellow)
            SocialProvider.Google ->
                Modifier
                    .background(Color.White)
                    .border(1.dp, MinoAndroidTheme.colors.lineNormalNeutral, CircleShape)
        }
    Box(
        modifier = modifier
            .size(AccountScreenTokens.LogoContainerSize)
            .clip(CircleShape)
            .then(background),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(provider.logoRes),
            contentDescription = null,
            modifier = Modifier.size(AccountScreenTokens.LogoSize),
        )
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
            .rippleSingleClickable(role = Role.Button, onClick = onClick)
            .padding(top = AccountScreenTokens.AddRowTopPadding),
        horizontalArrangement = Arrangement.spacedBy(AccountScreenTokens.IconSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(AccountScreenTokens.LogoContainerSize)
                .clip(CircleShape)
                .background(MinoAndroidTheme.colors.fillAlternative),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = MinoIcons.Plus,
                contentDescription = null,
                tint = MinoAndroidTheme.colors.labelNeutral,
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
        horizontalArrangement = Arrangement.spacedBy(AccountScreenTokens.IconSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MinoAndroidTheme.typography.body1NormalRegular,
            color = color,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = MinoIcons.ChevronRight,
            contentDescription = null,
            tint = MinoAndroidTheme.colors.labelAssistive,
            modifier = Modifier.size(AccountScreenTokens.ChevronSize),
        )
    }
}

@Composable
private fun AccountConfirmDialog(
    dialog: AccountDialog,
    connectedProviders: List<SocialProvider>,
    onIntent: (AccountIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val title: String
    val message: String
    val confirmLabel: String
    when (dialog) {
        is AccountDialog.Unlink -> {
            val name = stringResource(dialog.provider.nameRes)
            title = stringResource(R.string.mypage_account_unlink_dialog_title, name)
            message = stringResource(
                R.string.mypage_account_unlink_dialog_message,
                name,
                connectedProviders.filter { it != dialog.provider }.map { stringResource(it.nameRes) }.joinToString(),
            )
            confirmLabel = stringResource(R.string.mypage_account_unlink)
        }

        AccountDialog.SignOut -> {
            title = stringResource(R.string.mypage_account_sign_out_dialog_title)
            message = stringResource(R.string.mypage_account_sign_out_dialog_message)
            confirmLabel = stringResource(R.string.mypage_account_sign_out)
        }

        AccountDialog.Withdraw -> {
            title = stringResource(R.string.mypage_account_withdraw_dialog_title)
            message = stringResource(R.string.mypage_account_withdraw_dialog_message)
            confirmLabel = stringResource(R.string.mypage_account_withdraw_dialog_confirm)
        }
    }
    MinoDialog(
        title = title,
        message = message,
        confirmLabel = confirmLabel,
        onConfirmClick = { onIntent(AccountIntent.OnDialogConfirmed) },
        cancelLabel = stringResource(R.string.mypage_account_cancel),
        onCancelClick = { onIntent(AccountIntent.OnDialogDismissed) },
        onDismissRequest = { onIntent(AccountIntent.OnDialogDismissed) },
        modifier = modifier,
    )
}

@get:StringRes
private val SocialProvider.emailRes: Int
    get() =
        when (this) {
            SocialProvider.Kakao -> R.string.mypage_account_kakao_email
            SocialProvider.Google -> R.string.mypage_account_google_email
        }

private val SocialProvider.logoRes: Int
    get() =
        when (this) {
            SocialProvider.Kakao -> CommonUiR.drawable.ic_logo_kakao
            SocialProvider.Google -> CommonUiR.drawable.ic_logo_google
        }

private const val DISABLED_ALPHA = 0.4f

// 카카오 브랜드 색 — 디자인 시스템 토큰이 없다.
private val KakaoYellow = Color(0xFFFEE500)

private object AccountScreenTokens {
    val HorizontalPadding = 20.dp
    val TitleDescriptionSpacing = 4.dp
    val SectionSpacing = 16.dp
    val ProviderRowHeight = 58.dp
    val ProviderSpacing = 8.dp
    val LogoContainerSize = 24.dp
    val LogoSize = 14.dp
    val IconSpacing = 12.dp
    val AddRowTopPadding = 20.dp
    val DividerStripHeight = 12.dp
    val MenuVerticalPadding = 12.dp
    val MenuRowHeight = 44.dp
    val ChevronSize = 20.dp
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun AccountScreenPreview() {
    MinoAndroidAppTheme {
        AccountScreen(state = AccountUiState(), onIntent = {})
    }
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun AccountScreenAllConnectedPreview() {
    MinoAndroidAppTheme {
        AccountScreen(state = AccountUiState(connectedProviders = SocialProvider.entries), onIntent = {})
    }
}
