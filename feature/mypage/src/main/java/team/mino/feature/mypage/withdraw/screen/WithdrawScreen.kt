package team.mino.feature.mypage.withdraw.screen

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import team.mino.core.designsystem.component.actionarea.ActionAreaAction
import team.mino.core.designsystem.component.actionarea.MinoActionArea
import team.mino.core.designsystem.component.topnavigation.MinoTopNavigation
import team.mino.core.designsystem.foundation.icons.MinoIcons
import team.mino.core.designsystem.foundation.icons.icons.CircleCheck
import team.mino.core.designsystem.foundation.icons.icons.CircleCheckFill
import team.mino.core.designsystem.foundation.icons.icons.CircleExclamationFill
import team.mino.core.designsystem.theme.MinoAndroidAppTheme
import team.mino.core.designsystem.theme.MinoAndroidTheme
import team.mino.core.designsystem.util.modifier.selectable.rippleSingleSelectable
import team.mino.core.designsystem.util.preview.UiModePreviews
import team.mino.feature.mypage.R
import team.mino.feature.mypage.withdraw.vm.WithdrawIntent
import team.mino.feature.mypage.withdraw.vm.WithdrawUiState

@Composable
internal fun WithdrawScreen(
    state: WithdrawUiState,
    onIntent: (WithdrawIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        MinoTopNavigation(
            title = stringResource(R.string.mypage_withdraw_title),
            onBackClick = { onIntent(WithdrawIntent.OnBackClick) },
        )
        HorizontalDivider(
            thickness = WithdrawScreenTokens.TopDividerThickness,
            color = MinoAndroidTheme.colors.lineNormalNeutral,
        )
        WarningContent(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        )
        AgreementRow(
            checked = state.isAgreed,
            enabled = !state.isWithdrawing,
            onClick = { onIntent(WithdrawIntent.OnAgreementClick) },
        )
        MinoActionArea(
            mainAction = ActionAreaAction(
                text = stringResource(R.string.mypage_withdraw_button),
                onClick = { onIntent(WithdrawIntent.OnWithdrawClick) },
                enabled = state.isAgreed && !state.isWithdrawing,
                leadingIcon = if (state.isProgressVisible) {
                    { ButtonProgress() }
                } else {
                    null
                },
            ),
            divider = false,
        )
    }
}

@Composable
private fun WarningContent(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(
            horizontal = WithdrawScreenTokens.HorizontalPadding,
            vertical = WithdrawScreenTokens.TopPadding,
        ),
    ) {
        Text(
            text = stringResource(R.string.mypage_withdraw_heading),
            style = MinoAndroidTheme.typography.title2Bold,
            color = MinoAndroidTheme.colors.labelNormal,
        )
        Spacer(Modifier.height(WithdrawScreenTokens.HeadingSpacing))
        Text(
            text = stringResource(R.string.mypage_withdraw_description),
            style = MinoAndroidTheme.typography.label1NormalRegular,
            color = MinoAndroidTheme.colors.labelAlternative,
        )
        Spacer(Modifier.height(WithdrawScreenTokens.SectionSpacing))
        Column(verticalArrangement = Arrangement.spacedBy(WithdrawScreenTokens.WarningSpacing)) {
            WarningItem(R.string.mypage_withdraw_account_title, R.string.mypage_withdraw_account_description)
            WarningItem(R.string.mypage_withdraw_link_title, R.string.mypage_withdraw_link_description)
            WarningItem(R.string.mypage_withdraw_place_title, R.string.mypage_withdraw_place_description)
            WarningItem(R.string.mypage_withdraw_room_title, R.string.mypage_withdraw_room_description)
            WarningItem(R.string.mypage_withdraw_host_title, R.string.mypage_withdraw_host_description)
        }
    }
}

@Composable
private fun WarningItem(
    @StringRes titleRes: Int,
    @StringRes descriptionRes: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(WithdrawScreenTokens.IconSpacing),
    ) {
        Icon(
            imageVector = MinoIcons.CircleExclamationFill,
            contentDescription = null,
            tint = MinoAndroidTheme.colors.statusNegative,
            modifier = Modifier
                .padding(top = WithdrawScreenTokens.WarningIconTopPadding)
                .size(WithdrawScreenTokens.WarningIconSize),
        )
        Column(verticalArrangement = Arrangement.spacedBy(WithdrawScreenTokens.WarningTextSpacing)) {
            Text(
                text = stringResource(titleRes),
                style = MinoAndroidTheme.typography.body1NormalBold,
                color = MinoAndroidTheme.colors.labelNormal,
            )
            Text(
                text = stringResource(descriptionRes),
                style = MinoAndroidTheme.typography.label1NormalRegular,
                color = MinoAndroidTheme.colors.labelAlternative,
            )
        }
    }
}

@Composable
private fun AgreementRow(
    checked: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .rippleSingleSelectable(selected = checked, enabled = enabled, role = Role.Checkbox, onClick = onClick)
            .padding(
                start = WithdrawScreenTokens.HorizontalPadding,
                end = WithdrawScreenTokens.HorizontalPadding,
                top = WithdrawScreenTokens.AgreementTopPadding,
                bottom = WithdrawScreenTokens.AgreementBottomPadding,
            ),
        horizontalArrangement = Arrangement.spacedBy(WithdrawScreenTokens.AgreementIconSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (checked) MinoIcons.CircleCheckFill else MinoIcons.CircleCheck,
            contentDescription = null,
            tint = if (checked) MinoAndroidTheme.colors.primaryNormal else MinoAndroidTheme.colors.labelAssistive,
            modifier = Modifier.size(WithdrawScreenTokens.AgreementIconSize),
        )
        Text(
            text = stringResource(R.string.mypage_withdraw_agreement),
            style = MinoAndroidTheme.typography.body1NormalRegular,
            color = MinoAndroidTheme.colors.labelNormal,
        )
    }
}

/** 버튼의 아이콘 자리를 채운다. 크기는 버튼이 정한다. */
@Composable
private fun ButtonProgress(modifier: Modifier = Modifier) {
    CircularProgressIndicator(
        modifier = modifier.fillMaxSize(),
        color = LocalContentColor.current,
        strokeWidth = WithdrawScreenTokens.ProgressStrokeWidth,
        trackColor = Color.Transparent,
        strokeCap = StrokeCap.Round,
    )
}

private object WithdrawScreenTokens {
    val TopDividerThickness = 0.5.dp
    val HorizontalPadding = 20.dp
    val TopPadding = 24.dp
    val HeadingSpacing = 8.dp
    val SectionSpacing = 32.dp
    val WarningSpacing = 24.dp
    val WarningIconSize = 20.dp
    val WarningIconTopPadding = 2.dp
    val IconSpacing = 12.dp
    val WarningTextSpacing = 4.dp
    val AgreementTopPadding = 12.dp
    val AgreementBottomPadding = 4.dp
    val AgreementIconSize = 24.dp
    val AgreementIconSpacing = 8.dp

    // 처리 중 표시는 대조할 디자인이 없다.
    val ProgressStrokeWidth = 2.dp
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun WithdrawScreenPreview() {
    MinoAndroidAppTheme {
        WithdrawScreen(state = WithdrawUiState(), onIntent = {})
    }
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun WithdrawScreenAgreedPreview() {
    MinoAndroidAppTheme {
        WithdrawScreen(state = WithdrawUiState(isAgreed = true), onIntent = {})
    }
}

@Suppress("ComposeModifierMissing") // 프리뷰 함수는 modifier가 불필요
@UiModePreviews
@Composable
private fun WithdrawScreenWithdrawingPreview() {
    MinoAndroidAppTheme {
        WithdrawScreen(
            state = WithdrawUiState(isAgreed = true, isWithdrawing = true, isProgressVisible = true),
            onIntent = {},
        )
    }
}
